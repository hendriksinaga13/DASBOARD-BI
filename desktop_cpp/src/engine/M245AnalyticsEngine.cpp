#include "engine/M245AnalyticsEngine.h"
#include "engine/M245FilterEngine.h"
#include "engine/M245Formatters.h"

#include <algorithm>
#include <cmath>
#include <cstdio>
#include <map>
#include <set>
#include <unordered_map>
#include <unordered_set>

namespace m245 {

namespace {

struct BenchmarkTriple {
    double avg5w = 0.0;
    double avg13w = 0.0;
    double avgLm = 0.0;
};

struct HistoryAccumulator {
    std::map<std::string, double> byWeekKey;   // periode + "|" + week -> omset
    std::map<std::string, double> byPeriode;   // periode -> omset
};

int extractWeekOrder(const std::string& weekStr) {
    int val = 0;
    bool found = false;
    for (char c : weekStr) {
        if (std::isdigit(static_cast<unsigned char>(c))) {
            val = val * 10 + (c - '0');
            found = true;
        } else if (found) {
            break;
        }
    }
    return val;
}

std::string canonicalWeekKey(const TransactionRecord& tx) {
    char buf[32];
    int wk = extractWeekOrder(tx.week);
    // Year from the transaction day (periode may be "P11" / "11" without a year).
    std::string yr = tx.day.size() >= 4 ? tx.day.substr(0, 4)
                   : (tx.periode.size() >= 4 ? tx.periode.substr(0, 4) : "0000");
    std::snprintf(buf, sizeof(buf), "%s-W%02d", yr.c_str(), wk);
    return std::string(buf);
}

BenchmarkTriple computeBenchmarks(
    const HistoryAccumulator& acc,
    const std::vector<std::string>& prior5Weeks,
    const std::vector<std::string>& prior13Weeks,
    const std::string& prevPeriode,
    int lmWeeks
) {
    BenchmarkTriple out;

    if (!prior5Weeks.empty()) {
        double sum5 = 0.0;
        for (const auto& wk : prior5Weeks) {
            auto it = acc.byWeekKey.find(wk);
            if (it != acc.byWeekKey.end()) sum5 += it->second;
        }
        double div5 = static_cast<double>(std::max<size_t>(1, std::min<size_t>(5, prior5Weeks.size())));
        out.avg5w = sum5 / div5;
    }

    if (!prior13Weeks.empty()) {
        double sum13 = 0.0;
        for (const auto& wk : prior13Weeks) {
            auto it = acc.byWeekKey.find(wk);
            if (it != acc.byWeekKey.end()) sum13 += it->second;
        }
        double div13 = static_cast<double>(std::max<size_t>(1, std::min<size_t>(13, prior13Weeks.size())));
        out.avg13w = sum13 / div13;
    }

    if (!prevPeriode.empty() && lmWeeks > 0) {
        auto it = acc.byPeriode.find(prevPeriode);
        if (it != acc.byPeriode.end()) {
            out.avgLm = it->second / static_cast<double>(std::max(1, lmWeeks));
        }
    }

    return out;
}

double weightedWeeklyBaseline(
    double avg5w, bool has5w,
    double avg13w, bool has13w,
    double avgLm, bool hasLm
) {
    double weightSum = 0.0;
    double weightedVal = 0.0;
    if (has5w)  { weightSum += 0.50; weightedVal += 0.50 * avg5w; }
    if (has13w) { weightSum += 0.30; weightedVal += 0.30 * avg13w; }
    if (hasLm)  { weightSum += 0.20; weightedVal += 0.20 * avgLm; }
    if (weightSum <= 0.0) return 0.0;
    return std::max(0.0, weightedVal / weightSum);
}

TableCell textCell(const std::string& s) {
    return TableCell{s.empty() ? "—" : s, false, false, 0.0};
}

TableCell numCell(const std::string& display, double val, bool isPct = false) {
    return TableCell{display, true, isPct, val};
}

} // namespace

DashboardSnapshot M245AnalyticsEngine::computeDashboard(
    const std::vector<TransactionRecord>& allTransactions,
    const std::vector<OutletMasterRecord>& allMasterOutlets,
    const FilterState& filter,
    int workingDaysHk
) {
    DashboardSnapshot snap;
    snap.totalRawRows = static_cast<int>(allTransactions.size());

    if (allTransactions.empty() && allMasterOutlets.empty()) {
        return snap;
    }

    const int effectiveHk = std::max(1, workingDaysHk);
    const double exactWeeks = static_cast<double>(effectiveHk) / 6.0;

    // 1. Collect sorted periods & global historical week timeline
    std::set<std::string> periodSet;
    for (const auto& tx : allTransactions) {
        if (!tx.periode.empty()) periodSet.insert(tx.periode);
    }
    snap.allMonths.assign(periodSet.begin(), periodSet.end());
    snap.availableOptions = M245FilterEngine::buildAvailableOptions(allTransactions, allMasterOutlets);

    // Determine effective latest active period & previous period (LM)
    std::string latestActivePeriod;
    if (!filter.activeMonths.empty()) {
        latestActivePeriod = *filter.activeMonths.rbegin();
    } else if (!snap.allMonths.empty()) {
        latestActivePeriod = snap.allMonths.back();
    }

    std::string prevPeriod;
    for (auto it = snap.allMonths.rbegin(); it != snap.allMonths.rend(); ++it) {
        if (*it < latestActivePeriod) {
            prevPeriod = *it;
            break;
        }
    }

    // 2. Partition history (non-time filtered) and active filtered transactions
    std::vector<const TransactionRecord*> activeRows;
    activeRows.reserve(allTransactions.size());

    std::set<std::string> allWeekKeysSet;
    std::set<std::string> activeWeekKeysSet;
    std::set<std::string> activePeriodSet;
    std::set<std::string> lmWeekKeysSet;
    std::unordered_map<std::string, HistoryAccumulator> outletHistory;
    std::unordered_map<std::string, HistoryAccumulator> salesmanHistory;
    std::unordered_map<std::string, HistoryAccumulator> productHistory;

    for (const auto& tx : allTransactions) {
        if (M245FilterEngine::matchTransaction(tx, filter, /*ignoreTimeFilters=*/true)) {
            std::string wkKey = canonicalWeekKey(tx);
            allWeekKeysSet.insert(wkKey);
            if (!prevPeriod.empty() && tx.periode == prevPeriod) {
                lmWeekKeysSet.insert(wkKey);
            }
            double omset = tx.signedOmset();

            auto& oh = outletHistory[tx.outletKey];
            oh.byWeekKey[wkKey] += omset;
            if (!tx.periode.empty()) oh.byPeriode[tx.periode] += omset;

            auto& sh = salesmanHistory[tx.salesman];
            sh.byWeekKey[wkKey] += omset;
            if (!tx.periode.empty()) sh.byPeriode[tx.periode] += omset;

            std::string prodKey = tx.pcode.empty() ? tx.product : tx.pcode;
            auto& ph = productHistory[prodKey];
            ph.byWeekKey[wkKey] += omset;
            if (!tx.periode.empty()) ph.byPeriode[tx.periode] += omset;
        }

        if (M245FilterEngine::matchTransaction(tx, filter, /*ignoreTimeFilters=*/false)) {
            activeRows.push_back(&tx);
            activeWeekKeysSet.insert(canonicalWeekKey(tx));
            if (!tx.periode.empty()) activePeriodSet.insert(tx.periode);
        }
    }

    snap.filteredRowCount = static_cast<int>(activeRows.size());

    // Build strict prior 5-week and 13-week windows before activeWeekKey
    std::string activeWeekKey = !activeWeekKeysSet.empty()
        ? *activeWeekKeysSet.rbegin()
        : (!allWeekKeysSet.empty() ? *allWeekKeysSet.rbegin() : "");
    std::vector<std::string> priorWeeks;
    for (const auto& wk : allWeekKeysSet) {
        if (activeWeekKey.empty() || wk < activeWeekKey) {
            priorWeeks.push_back(wk);
        }
    }
    std::vector<std::string> recent5Weeks;
    std::vector<std::string> recent13Weeks;
    if (!priorWeeks.empty()) {
        size_t start5 = priorWeeks.size() > 5 ? priorWeeks.size() - 5 : 0;
        recent5Weeks.assign(priorWeeks.begin() + static_cast<std::ptrdiff_t>(start5), priorWeeks.end());
        size_t start13 = priorWeeks.size() > 13 ? priorWeeks.size() - 13 : 0;
        recent13Weeks.assign(priorWeeks.begin() + static_cast<std::ptrdiff_t>(start13), priorWeeks.end());
    }
    const int lmWeeks = static_cast<int>(lmWeekKeysSet.size());
    const bool has5w = !recent5Weeks.empty();
    const bool has13w = !recent13Weeks.empty();
    const bool hasLm = lmWeeks > 0;

    // 3. Aggregate KPI, Outlet, Salesman, Product, Channel & Region from activeRows
    struct OutletAgg {
        std::string key;
        std::string outletNo;
        std::string name;
        std::string salesman;
        std::string rayon;
        std::string kabupaten;
        std::string tipe;
        double capaiOmset = 0.0;
        double capaiCarton = 0.0;
        bool hasSale = false;
        std::string lastOrderDate;
    };

    struct SalesmanAgg {
        std::string salesman;
        double omset = 0.0;
        double qtyCarton = 0.0;
        std::unordered_set<std::string> oaSet;
        std::unordered_set<std::string> invoiceSet;
        std::unordered_set<std::string> daySet;
        std::unordered_set<std::string> ecSet;   // distinct day|outlet visits with faktur
        int lineCount = 0;
    };

    struct ProductAgg {
        std::string key;
        std::string pcode;
        std::string product;
        std::string subbrand;
        std::string divisi;
        std::string kemasan;
        double qtyCarton = 0.0;
        double omset = 0.0;
        int lineCount = 0;
    };

    struct RegionAgg {
        double omset = 0.0;
        std::unordered_set<std::string> oaSet;
        int lineCount = 0;
    };

    std::unordered_set<std::string> globalOaSet;
    std::unordered_set<std::string> globalInvoiceSet;
    std::unordered_set<std::string> globalDaySet;
    std::unordered_set<std::string> globalEcSet;
    std::unordered_map<std::string, OutletAgg> outletMap;
    std::unordered_map<std::string, SalesmanAgg> salesmanMap;
    std::unordered_map<std::string, ProductAgg> productMap;
    std::map<std::string, double> channelMap;
    std::map<std::string, RegionAgg> regionMap;

    KpiSummary kpi;
    for (const TransactionRecord* ptr : activeRows) {
        const TransactionRecord& tx = *ptr;
        double omset = tx.signedOmset();
        double carton = tx.signedCarton();

        kpi.omset += omset;
        kpi.qtyCarton += carton;
        kpi.lines++;
        if (tx.tt == "F") {
            kpi.grossFaktur += tx.amount;
            globalOaSet.insert(tx.outletKey);
            if (!tx.invoice.empty() && tx.invoice != "-") globalInvoiceSet.insert(tx.invoice);
            if (!tx.day.empty()) {
                globalDaySet.insert(tx.day);
                globalEcSet.insert(tx.day + "|" + tx.outletKey);
            }
        } else {
            kpi.grossReturn += tx.amount;
        }

        // Outlet
        auto& oa = outletMap[tx.outletKey];
        if (oa.key.empty()) {
            oa.key = tx.outletKey;
            oa.outletNo = tx.outletNo;
            oa.name = tx.outletName;
            oa.salesman = tx.salesman;
            oa.rayon = tx.rayon;
            oa.kabupaten = tx.kabupaten;
            oa.tipe = tx.tipe;
        }
        oa.capaiOmset += omset;
        oa.capaiCarton += carton;
        if (tx.tt == "F") oa.hasSale = true;
        if (tx.tt == "F" && tx.day > oa.lastOrderDate) {
            oa.lastOrderDate = tx.day;
        }

        // Salesman
        auto& sa = salesmanMap[tx.salesman];
        if (sa.salesman.empty()) sa.salesman = tx.salesman;
        sa.omset += omset;
        sa.qtyCarton += carton;
        sa.lineCount++;
        if (tx.tt == "F") {
            sa.oaSet.insert(tx.outletKey);
            if (!tx.invoice.empty() && tx.invoice != "-") sa.invoiceSet.insert(tx.invoice);
            if (!tx.day.empty()) {
                sa.daySet.insert(tx.day);
                sa.ecSet.insert(tx.day + "|" + tx.outletKey);
            }
        }

        // Product
        std::string pKey = tx.pcode.empty() ? tx.product : tx.pcode;
        auto& pa = productMap[pKey];
        if (pa.key.empty()) {
            pa.key = pKey;
            pa.pcode = tx.pcode.empty() ? "—" : tx.pcode;
            pa.product = tx.product;
            pa.subbrand = tx.subbrand.empty() ? "—" : tx.subbrand;
            pa.divisi = tx.divisi.empty() ? "—" : tx.divisi;
            pa.kemasan = tx.kemasan.empty() ? "—" : tx.kemasan;
        }
        pa.qtyCarton += carton;
        pa.omset += omset;
        pa.lineCount++;

        // Channel & Region
        std::string ch = tx.channel.empty() ? "Lainnya" : tx.channel;
        channelMap[ch] += omset;

        std::string kab = tx.kabupaten.empty() ? "Lainnya" : tx.kabupaten;
        auto& ra = regionMap[kab];
        ra.omset += omset;
        ra.lineCount++;
        if (tx.tt == "F") ra.oaSet.insert(tx.outletKey);
    }

    // 4. Merge DMP Master Outlets for OA Coverage & "Belum Transaksi"
    std::unordered_map<std::string, const OutletMasterRecord*> masterByKey;
    for (const auto& m : allMasterOutlets) {
        if (M245FilterEngine::matchOutlet(m, filter)) {
            masterByKey[m.outletKey] = &m;
        }
    }

    kpi.oa = static_cast<int>(globalOaSet.size());
    kpi.masterCount = static_cast<int>(masterByKey.size());
    kpi.invoices = static_cast<int>(globalInvoiceSet.size());
    kpi.activeDays = static_cast<int>(globalDaySet.size());
    // EC = distinct outlet visits with faktur per active day (same definition as Android).
    kpi.efektifCall = (kpi.activeDays > 0) ? (static_cast<double>(globalEcSet.size()) / static_cast<double>(kpi.activeDays)) : 0.0;
    kpi.retRatePct = (kpi.grossFaktur > 1e-6) ? (kpi.grossReturn / kpi.grossFaktur * 100.0) : 0.0;

    const int elapsedHk = (kpi.activeDays == 0)
        ? 0
        : (activePeriodSet.size() <= 1 ? std::clamp(kpi.activeDays, 1, effectiveHk) : effectiveHk);
    const double pacingRatio = (activePeriodSet.size() <= 1 && elapsedHk > 0)
        ? (static_cast<double>(elapsedHk) / static_cast<double>(effectiveHk))
        : 1.0;

    // Combine Active Outlets + Unvisited Master Outlets
    std::unordered_set<std::string> seenOutletKeys;
    for (const auto& kv : outletMap) {
        const auto& oa = kv.second;
        seenOutletKeys.insert(oa.key);

        OutletMonitoringRow row;
        row.key = oa.key;
        row.outletNo = oa.outletNo.empty() ? "—" : oa.outletNo;
        row.name = oa.name;
        row.salesman = oa.salesman;
        row.rayon = oa.rayon;
        row.kabupaten = oa.kabupaten;
        row.tipe = oa.tipe.empty() ? "—" : oa.tipe;

        auto mIt = masterByKey.find(oa.key);
        if (mIt != masterByKey.end()) {
            const auto* m = mIt->second;
            if (row.outletNo == "—" && !m->outletNo.empty()) row.outletNo = m->outletNo;
            if (row.rayon.empty() || row.rayon == "—") row.rayon = m->rayon;
            if (row.kabupaten.empty()) row.kabupaten = m->kabupaten;
            if (row.tipe == "—" && !m->tipe.empty()) row.tipe = m->tipe;
        }

        auto hIt = outletHistory.find(oa.key);
        if (hIt != outletHistory.end()) {
            auto bm = computeBenchmarks(hIt->second, recent5Weeks, recent13Weeks, prevPeriod, lmWeeks);
            row.avg5wOmset = bm.avg5w;
            row.avg13wOmset = bm.avg13w;
            row.avgLmOmset = bm.avgLm;
        }

        double weeklyBaseline = weightedWeeklyBaseline(row.avg5wOmset, has5w, row.avg13wOmset, has13w, row.avgLmOmset, hasLm);
        row.targetOmset = weeklyBaseline * exactWeeks;
        row.pacingTargetOmset = row.targetOmset * pacingRatio;
        row.capaiOmset = oa.capaiOmset;
        row.gapOmset = row.capaiOmset - row.targetOmset;
        row.pacingGapOmset = row.capaiOmset - row.pacingTargetOmset;
        row.elapsedHk = elapsedHk;
        row.targetHk = effectiveHk;
        row.achievementPct = (row.targetOmset > 1e-6) ? (row.capaiOmset / row.targetOmset * 100.0) : (row.capaiOmset > 0.0 ? 100.0 : 0.0);
        row.capaiCarton = oa.capaiCarton;
        row.lastOrderDate = oa.lastOrderDate.empty() ? "—" : oa.lastOrderDate;
        row.isNotYet = false;
        row.healthStatus = (row.pacingTargetOmset > 1e-6 && row.capaiOmset < row.pacingTargetOmset)
            ? OutletHealthStatus::DI_BAWAH_TARGET
            : OutletHealthStatus::TERCAPAI;

        // Return-only outlets (no faktur in the period) are not counted as "Aktif".
        if (oa.hasSale) snap.outletAktif.push_back(row);
        snap.outletSemua.push_back(std::move(row));
    }

    int notYetCounter = 0;
    for (const auto& kv : masterByKey) {
        if (seenOutletKeys.count(kv.first)) continue;
        const auto* m = kv.second;
        notYetCounter++;

        OutletMonitoringRow row;
        row.key = m->outletKey;
        row.outletNo = m->outletNo.empty() ? "—" : m->outletNo;
        row.name = m->name;
        row.salesman = m->salesman.empty() ? "—" : m->salesman;
        row.rayon = m->rayon.empty() ? "—" : m->rayon;
        row.kabupaten = m->kabupaten;
        row.tipe = m->tipe.empty() ? "—" : m->tipe;

        auto hIt = outletHistory.find(m->outletKey);
        if (hIt != outletHistory.end()) {
            auto bm = computeBenchmarks(hIt->second, recent5Weeks, recent13Weeks, prevPeriod, lmWeeks);
            row.avg5wOmset = bm.avg5w;
            row.avg13wOmset = bm.avg13w;
            row.avgLmOmset = bm.avgLm;
        }

        double weeklyBaseline = weightedWeeklyBaseline(row.avg5wOmset, has5w, row.avg13wOmset, has13w, row.avgLmOmset, hasLm);
        row.targetOmset = weeklyBaseline * exactWeeks;
        row.pacingTargetOmset = row.targetOmset * pacingRatio;
        row.capaiOmset = 0.0;
        row.gapOmset = -row.targetOmset;
        row.pacingGapOmset = -row.pacingTargetOmset;
        row.elapsedHk = elapsedHk;
        row.targetHk = effectiveHk;
        row.achievementPct = 0.0;
        row.capaiCarton = 0.0;
        row.lastOrderDate = "—";
        row.isNotYet = true;
        row.healthStatus = OutletHealthStatus::BELUM_TRANSAKSI;

        snap.outletBelum.push_back(row);
        snap.outletSemua.push_back(std::move(row));
    }

    kpi.notYetCount = notYetCounter;
    kpi.coveragePct = (kpi.masterCount > 0)
        ? (static_cast<double>(kpi.masterCount - kpi.notYetCount) / static_cast<double>(kpi.masterCount) * 100.0)
        : (kpi.oa > 0 ? 100.0 : 0.0);
    snap.kpi = kpi;

    auto outletSort = [](const OutletMonitoringRow& a, const OutletMonitoringRow& b) {
        if (std::abs(a.capaiOmset - b.capaiOmset) > 1e-3) return a.capaiOmset > b.capaiOmset;
        return a.targetOmset > b.targetOmset;
    };
    std::sort(snap.outletSemua.begin(), snap.outletSemua.end(), outletSort);
    std::sort(snap.outletAktif.begin(), snap.outletAktif.end(), outletSort);
    std::sort(snap.outletBelum.begin(), snap.outletBelum.end(), [](const OutletMonitoringRow& a, const OutletMonitoringRow& b) {
        return a.targetOmset > b.targetOmset;
    });

    // 5. Salesman Table (11 columns)
    const double totalOmsetForShare = kpi.omset;
    auto sharePctOf = [totalOmsetForShare](double v) {
        return (totalOmsetForShare > 1e-6) ? (v / totalOmsetForShare) * 100.0 : 0.0;
    };
    for (const auto& kv : salesmanMap) {
        const auto& sa = kv.second;
        SalesmanRow row;
        row.salesman = sa.salesman;
        row.omset = sa.omset;
        row.sharePct = sharePctOf(sa.omset);
        row.qtyCarton = sa.qtyCarton;
        row.oa = static_cast<int>(sa.oaSet.size());
        row.invoices = static_cast<int>(sa.invoiceSet.size());
        row.efektifCall = !sa.daySet.empty() ? (static_cast<double>(sa.ecSet.size()) / static_cast<double>(sa.daySet.size())) : 0.0;
        row.lineCount = sa.lineCount;

        auto hIt = salesmanHistory.find(sa.salesman);
        if (hIt != salesmanHistory.end()) {
            auto bm = computeBenchmarks(hIt->second, recent5Weeks, recent13Weeks, prevPeriod, lmWeeks);
            row.avg5wOmset = bm.avg5w;
            row.avg13wOmset = bm.avg13w;
            row.avgLmOmset = bm.avgLm;
        }
        snap.salesmanTable.push_back(std::move(row));
    }
    std::sort(snap.salesmanTable.begin(), snap.salesmanTable.end(), [](const SalesmanRow& a, const SalesmanRow& b) {
        return a.omset > b.omset;
    });

    // 6. Product Table (12 columns)
    for (const auto& kv : productMap) {
        const auto& pa = kv.second;
        ProductRow row;
        row.pcode = pa.pcode;
        row.product = pa.product;
        row.subbrand = pa.subbrand;
        row.divisi = pa.divisi;
        row.kemasan = pa.kemasan;
        row.qtyCarton = pa.qtyCarton;
        row.omset = pa.omset;
        row.sharePct = sharePctOf(pa.omset);
        row.lineCount = pa.lineCount;

        auto hIt = productHistory.find(pa.key);
        if (hIt != productHistory.end()) {
            auto bm = computeBenchmarks(hIt->second, recent5Weeks, recent13Weeks, prevPeriod, lmWeeks);
            row.avg5wOmset = bm.avg5w;
            row.avg13wOmset = bm.avg13w;
            row.avgLmOmset = bm.avgLm;
        }
        snap.productTable.push_back(std::move(row));
    }
    std::sort(snap.productTable.begin(), snap.productTable.end(), [](const ProductRow& a, const ProductRow& b) {
        return a.omset > b.omset;
    });

    // 7. Channels & Regions
    for (const auto& kv : channelMap) {
        snap.channels.push_back({kv.first, kv.second, sharePctOf(kv.second)});
    }
    std::sort(snap.channels.begin(), snap.channels.end(), [](const ChannelShareRow& a, const ChannelShareRow& b) {
        return a.omset > b.omset;
    });

    for (const auto& kv : regionMap) {
        snap.regions.push_back({kv.first, kv.second.omset, sharePctOf(kv.second.omset), static_cast<int>(kv.second.oaSet.size()), kv.second.lineCount});
    }
    std::sort(snap.regions.begin(), snap.regions.end(), [](const RegionRow& a, const RegionRow& b) {
        return a.omset > b.omset;
    });

    // 8. Automatic Insight Engine
    if (kpi.retRatePct >= 2.5) {
        snap.insights.push_back({
            kpi.retRatePct >= 5.0 ? InsightSeverity::KRITIS : InsightSeverity::PERHATIAN,
            "Kualitas Penjualan",
            "Rasio Return di Atas Ambang Batas",
            "Return " + fmt::fmtPct(kpi.retRatePct),
            "Total nilai retur mencapai " + fmt::compactRp(kpi.grossReturn) + " dari bruto " + fmt::compactRp(kpi.grossFaktur) + ".",
            "Audit faktur retur terbesar berdasarkan SKU dan cek kondisi stok/ED di outlet terkait."
        });
    }

    if (!snap.outletBelum.empty()) {
        double lostPotential = 0.0;
        for (const auto& o : snap.outletBelum) lostPotential += o.targetOmset;
        snap.insights.push_back({
            snap.outletBelum.size() >= 5 ? InsightSeverity::KRITIS : InsightSeverity::PERHATIAN,
            "Coverage Outlet",
            std::to_string(snap.outletBelum.size()) + " Outlet Master Belum Transaksi",
            "Potensi " + fmt::compactRp(lostPotential),
            "Coverage OA saat ini " + fmt::fmtPct(kpi.coveragePct) + " (" + std::to_string(kpi.oa) + " dari " + std::to_string(kpi.masterCount) + " master outlet).",
            "Prioritaskan kunjungan salesman pada outlet belum transaksi dengan histori 5W/13W tertinggi."
        });
    }

    if (!snap.salesmanTable.empty() && snap.salesmanTable.front().sharePct >= 40.0) {
        const auto& top = snap.salesmanTable.front();
        snap.insights.push_back({
            InsightSeverity::PERHATIAN,
            "Konsentrasi Tim",
            "Ketergantungan Tinggi pada " + top.salesman,
            "Share " + fmt::fmtPct(top.sharePct),
            top.salesman + " menyumbang " + fmt::compactRp(top.omset) + " dari total omset cabang.",
            "Lakukan pendampingan lapangan pada salesman berperingkat bawah untuk meratakan kontribusi."
        });
    }

    int belowTargetCount = 0;
    double totalNegativeGap = 0.0;
    for (const auto& o : snap.outletAktif) {
        if (o.healthStatus == OutletHealthStatus::DI_BAWAH_TARGET) {
            belowTargetCount++;
            if (o.gapOmset < 0.0) totalNegativeGap += std::abs(o.gapOmset);
        }
    }
    if (belowTargetCount > 0) {
        snap.insights.push_back({
            InsightSeverity::PELUANG,
            "Optimasi Outlet Aktif",
            std::to_string(belowTargetCount) + " Outlet Aktif Masih di Bawah Benchmark",
            "Gap " + fmt::compactRp(totalNegativeGap),
            "Outlet sudah bertransaksi namun masih di bawah rata-rata historis 5W/13W/LM.",
            "Dorong repeat order dan tambah SKU fokus pada kunjungan minggu berjalan."
        });
    }

    return snap;
}

TableExportDocument M245AnalyticsEngine::buildExportDocument(
    ExportTabScope scope,
    const DashboardSnapshot& snap,
    const FilterState& filter,
    const std::string& generatedAtLabel
) {
    TableExportDocument doc;
    doc.filterSummary = M245FilterEngine::describeFilterSummary(filter, snap.allMonths);
    doc.generatedAtLabel = generatedAtLabel;

    const auto& k = snap.kpi;

    if (scope == ExportTabScope::OVERVIEW) {
        doc.fileSlug = "overview";
        doc.title = "Laporan Overview Penjualan M245";
        doc.subtitle = "Ringkasan KPI, Channel, Top Salesman, Top Produk & Wilayah";
        doc.kpis = {
            {"Total Omset", fmt::compactRp(k.omset)},
            {"Qty Karton", fmt::fmtDec1(k.qtyCarton) + " ktn"},
            {"Outlet Aktif (OA)", fmt::fmtInt(k.oa) + " / " + fmt::fmtInt(k.masterCount)},
            {"Coverage OA", fmt::fmtPct(k.coveragePct)},
            {"Efektif Call (EC)", fmt::fmtDec1(k.efektifCall)},
            {"Return Rate", fmt::fmtPct(k.retRatePct)}
        };
        doc.headers = {"Kategori", "Item", "Omset (Rp)", "Kontribusi %", "Detail Tambahan"};
        for (const auto& ch : snap.channels) {
            doc.rows.push_back({textCell("Channel"), textCell(ch.label), numCell(fmt::compactRp(ch.omset), ch.omset), numCell(fmt::fmtPct(ch.sharePct), ch.sharePct, true), textCell("Distribusi Channel")});
        }
        size_t sLimit = std::min<size_t>(snap.salesmanTable.size(), 10);
        for (size_t i = 0; i < sLimit; ++i) {
            const auto& s = snap.salesmanTable[i];
            doc.rows.push_back({textCell("Top Salesman #" + std::to_string(i + 1)), textCell(s.salesman), numCell(fmt::compactRp(s.omset), s.omset), numCell(fmt::fmtPct(s.sharePct), s.sharePct, true), textCell("OA " + std::to_string(s.oa) + " · EC " + fmt::fmtDec1(s.efektifCall))});
        }
        size_t pLimit = std::min<size_t>(snap.productTable.size(), 10);
        for (size_t i = 0; i < pLimit; ++i) {
            const auto& p = snap.productTable[i];
            doc.rows.push_back({textCell("Top Produk #" + std::to_string(i + 1)), textCell(p.product), numCell(fmt::compactRp(p.omset), p.omset), numCell(fmt::fmtPct(p.sharePct), p.sharePct, true), textCell(fmt::fmtDec1(p.qtyCarton) + " ktn · " + p.subbrand)});
        }
        for (const auto& r : snap.regions) {
            doc.rows.push_back({textCell("Wilayah"), textCell(r.kabupaten), numCell(fmt::compactRp(r.omset), r.omset), numCell(fmt::fmtPct(r.sharePct), r.sharePct, true), textCell("OA " + std::to_string(r.oa) + " · " + std::to_string(r.lineCount) + " baris")});
        }
    } else if (scope == ExportTabScope::OUTLET_SEMUA || scope == ExportTabScope::OUTLET_AKTIF || scope == ExportTabScope::OUTLET_BELUM) {
        const auto& list = (scope == ExportTabScope::OUTLET_AKTIF)
            ? snap.outletAktif
            : (scope == ExportTabScope::OUTLET_BELUM ? snap.outletBelum : snap.outletSemua);
        std::string tabLabel = (scope == ExportTabScope::OUTLET_AKTIF) ? "Aktif" : (scope == ExportTabScope::OUTLET_BELUM ? "Belum Transaksi" : "Semua");

        double totCapai = 0.0, totTgt = 0.0, totGap = 0.0, totCtn = 0.0;
        int achieved = 0, notYet = 0;
        for (const auto& o : list) {
            totCapai += o.capaiOmset;
            totTgt += o.targetOmset;
            totGap += o.gapOmset;
            totCtn += o.capaiCarton;
            if (o.healthStatus == OutletHealthStatus::TERCAPAI) achieved++;
            if (o.isNotYet) notYet++;
        }

        doc.fileSlug = "outlet_" + fmt::normKey(tabLabel);
        doc.title = "Monitoring Outlet — " + tabLabel;
        doc.subtitle = "Evaluasi pencapaian omset, karton & benchmark historis 5W/13W/LM";
        doc.kpis = {
            {"Jumlah Outlet", fmt::fmtInt(static_cast<int64_t>(list.size())) + " (" + tabLabel + ")"},
            {"Capai Omset", fmt::compactRp(totCapai)},
            {"Target 5W/13W", fmt::compactRp(totTgt)},
            {"Total Gap", fmt::compactRp(totGap)},
            {"Capai Karton", fmt::fmtDec1(totCtn) + " ktn"},
            {"Tercapai / Belum", std::to_string(achieved) + " / " + std::to_string(notYet)}
        };
        doc.headers = {
            "No Outlet", "Nama Outlet", "Salesman", "Rayon", "Kabupaten", "Tipe", "Status",
            "Avg 5W", "Avg 13W", "Avg LM", "Target Bln", "Target MTD", "Capai Neto",
            "Gap Bln", "Capai %", "Capai Ktn", "Order Terakhir"
        };
        for (const auto& o : list) {
            doc.rows.push_back({
                textCell(o.outletNo),
                textCell(o.name),
                textCell(o.salesman),
                textCell(o.rayon),
                textCell(o.kabupaten),
                textCell(o.tipe),
                textCell(outletHealthLabel(o.healthStatus)),
                numCell(fmt::compactRp(o.avg5wOmset), o.avg5wOmset),
                numCell(fmt::compactRp(o.avg13wOmset), o.avg13wOmset),
                numCell(fmt::compactRp(o.avgLmOmset), o.avgLmOmset),
                numCell(fmt::compactRp(o.targetOmset), o.targetOmset),
                numCell(fmt::compactRp(o.pacingTargetOmset), o.pacingTargetOmset),
                numCell(fmt::compactRp(o.capaiOmset), o.capaiOmset),
                numCell(fmt::compactRp(o.gapOmset), o.gapOmset),
                numCell(fmt::fmtPct(o.achievementPct), o.achievementPct, true),
                numCell(fmt::fmtDec1(o.capaiCarton), o.capaiCarton),
                textCell(o.lastOrderDate)
            });
        }
    } else if (scope == ExportTabScope::SALESMAN) {
        doc.fileSlug = "salesman";
        doc.title = "Laporan Performa Salesman";
        doc.subtitle = "Kontribusi omset, karton, OA, EC & benchmark historis 5W/13W/LM";
        doc.kpis = {
            {"Salesman Aktif", fmt::fmtInt(static_cast<int64_t>(snap.salesmanTable.size()))},
            {"Total Omset", fmt::compactRp(k.omset)},
            {"Qty Karton", fmt::fmtDec1(k.qtyCarton) + " ktn"},
            {"Total OA", fmt::fmtInt(k.oa)},
            {"Total Faktur", fmt::fmtInt(k.invoices)},
            {"Rata-rata EC", fmt::fmtDec1(k.efektifCall)}
        };
        doc.headers = {
            "Salesman", "Omset (Rp)", "Kontribusi %", "Qty Karton", "OA",
            "EC", "Faktur", "Baris", "Avg 5W", "Avg 13W", "Avg LM"
        };
        for (const auto& s : snap.salesmanTable) {
            doc.rows.push_back({
                textCell(s.salesman),
                numCell(fmt::compactRp(s.omset), s.omset),
                numCell(fmt::fmtPct(s.sharePct), s.sharePct, true),
                numCell(fmt::fmtDec1(s.qtyCarton), s.qtyCarton),
                numCell(fmt::fmtInt(s.oa), static_cast<double>(s.oa)),
                numCell(fmt::fmtDec1(s.efektifCall), s.efektifCall),
                numCell(fmt::fmtInt(s.invoices), static_cast<double>(s.invoices)),
                numCell(fmt::fmtInt(s.lineCount), static_cast<double>(s.lineCount)),
                numCell(fmt::compactRp(s.avg5wOmset), s.avg5wOmset),
                numCell(fmt::compactRp(s.avg13wOmset), s.avg13wOmset),
                numCell(fmt::compactRp(s.avgLmOmset), s.avgLmOmset)
            });
        }
    } else if (scope == ExportTabScope::PRODUK) {
        doc.fileSlug = "produk";
        doc.title = "Laporan Kontribusi Produk & SKU";
        doc.subtitle = "Pergerakan karton, omset, share & benchmark 5W/13W/LM";
        doc.kpis = {
            {"SKU Aktif", fmt::fmtInt(static_cast<int64_t>(snap.productTable.size()))},
            {"Total Omset", fmt::compactRp(k.omset)},
            {"Qty Karton", fmt::fmtDec1(k.qtyCarton) + " ktn"},
            {"Total Baris", fmt::fmtInt(k.lines)},
            {"Outlet Aktif", fmt::fmtInt(k.oa)},
            {"Return Rate", fmt::fmtPct(k.retRatePct)}
        };
        doc.headers = {
            "Pcode", "Produk / SKU", "Subbrand", "Divisi", "Kemasan",
            "Qty Karton", "Omset (Rp)", "Kontribusi %", "Avg 5W", "Avg 13W", "Avg LM", "Baris"
        };
        for (const auto& p : snap.productTable) {
            doc.rows.push_back({
                textCell(p.pcode),
                textCell(p.product),
                textCell(p.subbrand),
                textCell(p.divisi),
                textCell(p.kemasan),
                numCell(fmt::fmtDec1(p.qtyCarton), p.qtyCarton),
                numCell(fmt::compactRp(p.omset), p.omset),
                numCell(fmt::fmtPct(p.sharePct), p.sharePct, true),
                numCell(fmt::compactRp(p.avg5wOmset), p.avg5wOmset),
                numCell(fmt::compactRp(p.avg13wOmset), p.avg13wOmset),
                numCell(fmt::compactRp(p.avgLmOmset), p.avgLmOmset),
                numCell(fmt::fmtInt(p.lineCount), static_cast<double>(p.lineCount))
            });
        }
    } else {
        doc.fileSlug = "insight";
        doc.title = "Laporan Insight Cerdas M245";
        doc.subtitle = "Deteksi otomatis risiko retur, coverage outlet & peluang pertumbuhan";
        int kritis = 0, perhatian = 0, peluang = 0;
        for (const auto& item : snap.insights) {
            if (item.severity == InsightSeverity::KRITIS) kritis++;
            else if (item.severity == InsightSeverity::PERHATIAN) perhatian++;
            else peluang++;
        }
        doc.kpis = {
            {"Total Insight", fmt::fmtInt(static_cast<int64_t>(snap.insights.size()))},
            {"Kritis", fmt::fmtInt(kritis)},
            {"Perhatian", fmt::fmtInt(perhatian)},
            {"Peluang", fmt::fmtInt(peluang)}
        };
        doc.headers = {"Prioritas", "Kategori", "Judul Insight", "Dampak", "Analisa", "Rekomendasi Aksi"};
        for (const auto& it : snap.insights) {
            doc.rows.push_back({
                textCell(insightSeverityLabel(it.severity)),
                textCell(it.category),
                textCell(it.title),
                textCell(it.metricBadge),
                textCell(it.analysis),
                textCell(it.recommendation)
            });
        }
    }

    return doc;
}

} // namespace m245
