#include "engine/M245FilterEngine.h"
#include "engine/M245Formatters.h"

#include <algorithm>
#include <set>
#include <sstream>

namespace m245 {

bool M245FilterEngine::isTimeDimension(FilterDimension dim) {
    return dim == FilterDimension::PERIODE ||
           dim == FilterDimension::WEEK ||
           dim == FilterDimension::TANGGAL;
}

bool M245FilterEngine::isProductDimension(FilterDimension dim) {
    return dim == FilterDimension::DIVISI ||
           dim == FilterDimension::SUBBRAND ||
           dim == FilterDimension::PRODUK;
}

std::string M245FilterEngine::extractFromTransaction(const TransactionRecord& tx, FilterDimension dim) {
    switch (dim) {
        case FilterDimension::PERIODE:     return tx.periode;
        case FilterDimension::WEEK:        return tx.week;
        case FilterDimension::TANGGAL:     return tx.day;
        case FilterDimension::RAYON:       return tx.rayon;
        case FilterDimension::SALESMAN:    return tx.salesman;
        case FilterDimension::SALES_TEAM:  return tx.salesTeam;
        case FilterDimension::DIVISI:      return tx.divisi;
        case FilterDimension::SUBBRAND:    return tx.subbrand;
        case FilterDimension::PRODUK:      return tx.product;
        case FilterDimension::KABUPATEN:   return tx.kabupaten;
        case FilterDimension::KECAMATAN:   return tx.kecamatan;
        case FilterDimension::TIPE_OUTLET: return tx.tipe;
        case FilterDimension::CHANNEL:     return tx.channel;
    }
    return "";
}

std::string M245FilterEngine::extractFromOutlet(const OutletMasterRecord& o, FilterDimension dim) {
    switch (dim) {
        case FilterDimension::RAYON:       return o.rayon;
        case FilterDimension::SALESMAN:    return o.salesman;
        case FilterDimension::SALES_TEAM:  return o.salesTeam;
        case FilterDimension::KABUPATEN:   return o.kabupaten;
        case FilterDimension::KECAMATAN:   return o.kecamatan;
        case FilterDimension::TIPE_OUTLET: return o.tipe;
        case FilterDimension::CHANNEL:     return o.channel;
        default:                           return "";
    }
}

bool M245FilterEngine::matchTransaction(
    const TransactionRecord& tx,
    const FilterState& filter,
    bool ignoreTimeFilters
) {
    if (!ignoreTimeFilters) {
        if (!filter.activeMonths.empty() && filter.activeMonths.find(tx.periode) == filter.activeMonths.end()) {
            return false;
        }
        if (!filter.fromDate.empty() && tx.day < filter.fromDate) {
            return false;
        }
        if (!filter.toDate.empty() && tx.day > filter.toDate) {
            return false;
        }
    }

    if (filter.transType == TransTypeFilter::FAKTUR && tx.tt != "F") return false;
    if (filter.transType == TransTypeFilter::RETURN_ONLY && tx.tt != "R") return false;

    for (const auto& kv : filter.selections) {
        if (kv.second.empty()) continue;
        if (ignoreTimeFilters && isTimeDimension(kv.first)) continue;
        std::string val = extractFromTransaction(tx, kv.first);
        if (kv.second.find(val) == kv.second.end()) {
            return false;
        }
    }

    if (!filter.query.empty()) {
        bool hit = fmt::containsIgnoreCase(tx.outletName, filter.query) ||
                   fmt::containsIgnoreCase(tx.outletNo, filter.query) ||
                   fmt::containsIgnoreCase(tx.salesman, filter.query) ||
                   fmt::containsIgnoreCase(tx.rayon, filter.query) ||
                   fmt::containsIgnoreCase(tx.product, filter.query) ||
                   fmt::containsIgnoreCase(tx.pcode, filter.query) ||
                   fmt::containsIgnoreCase(tx.subbrand, filter.query) ||
                   fmt::containsIgnoreCase(tx.invoice, filter.query);
        if (!hit) return false;
    }

    return true;
}

bool M245FilterEngine::matchOutlet(
    const OutletMasterRecord& outlet,
    const FilterState& filter
) {
    for (const auto& kv : filter.selections) {
        if (kv.second.empty()) continue;
        if (isTimeDimension(kv.first) || isProductDimension(kv.first)) continue;
        std::string val = extractFromOutlet(outlet, kv.first);
        if (kv.second.find(val) == kv.second.end()) {
            return false;
        }
    }

    if (!filter.query.empty()) {
        bool hit = fmt::containsIgnoreCase(outlet.name, filter.query) ||
                   fmt::containsIgnoreCase(outlet.outletNo, filter.query) ||
                   fmt::containsIgnoreCase(outlet.salesman, filter.query) ||
                   fmt::containsIgnoreCase(outlet.rayon, filter.query) ||
                   fmt::containsIgnoreCase(outlet.kabupaten, filter.query) ||
                   fmt::containsIgnoreCase(outlet.tipe, filter.query);
        if (!hit) return false;
    }

    return true;
}

std::map<FilterDimension, std::vector<std::string>> M245FilterEngine::buildAvailableOptions(
    const std::vector<TransactionRecord>& transactions,
    const std::vector<OutletMasterRecord>& outlets
) {
    const FilterDimension allDims[] = {
        FilterDimension::PERIODE, FilterDimension::WEEK, FilterDimension::TANGGAL,
        FilterDimension::RAYON, FilterDimension::SALESMAN, FilterDimension::SALES_TEAM,
        FilterDimension::DIVISI, FilterDimension::SUBBRAND, FilterDimension::PRODUK,
        FilterDimension::KABUPATEN, FilterDimension::KECAMATAN, FilterDimension::TIPE_OUTLET,
        FilterDimension::CHANNEL
    };

    std::map<FilterDimension, std::set<std::string>> sets;
    for (const auto& tx : transactions) {
        for (FilterDimension dim : allDims) {
            std::string val = fmt::trim(extractFromTransaction(tx, dim));
            if (!val.empty() && val != "—") sets[dim].insert(val);
        }
    }
    for (const auto& o : outlets) {
        for (FilterDimension dim : allDims) {
            if (isTimeDimension(dim) || isProductDimension(dim)) continue;
            std::string val = fmt::trim(extractFromOutlet(o, dim));
            if (!val.empty() && val != "—") sets[dim].insert(val);
        }
    }

    std::map<FilterDimension, std::vector<std::string>> result;
    for (auto& kv : sets) {
        result[kv.first] = std::vector<std::string>(kv.second.begin(), kv.second.end());
    }
    return result;
}

std::string M245FilterEngine::describeFilterSummary(
    const FilterState& filter,
    const std::vector<std::string>& allMonths
) {
    std::vector<std::string> parts;
    if (!filter.activeMonths.empty()) {
        if (filter.activeMonths.size() == allMonths.size() && !allMonths.empty()) {
            parts.push_back("Semua Periode (" + std::to_string(allMonths.size()) + " bln)");
        } else {
            std::ostringstream oss;
            oss << "Periode: ";
            int shown = 0;
            for (const auto& m : filter.activeMonths) {
                if (shown > 0) oss << ", ";
                if (shown < 3) oss << m;
                ++shown;
            }
            if (shown > 3) oss << " +" << (shown - 3);
            parts.push_back(oss.str());
        }
    }
    if (!filter.fromDate.empty() || !filter.toDate.empty()) {
        parts.push_back((filter.fromDate.empty() ? "Awal" : filter.fromDate) +
                        " s/d " +
                        (filter.toDate.empty() ? "Akhir" : filter.toDate));
    }
    if (filter.transType == TransTypeFilter::FAKTUR) parts.push_back("Faktur (F)");
    if (filter.transType == TransTypeFilter::RETURN_ONLY) parts.push_back("Return (R)");
    if (!filter.query.empty()) parts.push_back("Cari: \"" + filter.query + "\"");

    auto dimLabel = [](FilterDimension d) -> const char* {
        switch (d) {
            case FilterDimension::PERIODE: return "Periode";
            case FilterDimension::WEEK: return "Week";
            case FilterDimension::TANGGAL: return "Tanggal";
            case FilterDimension::RAYON: return "Rayon";
            case FilterDimension::SALESMAN: return "Salesman";
            case FilterDimension::SALES_TEAM: return "Sales Team";
            case FilterDimension::DIVISI: return "Divisi";
            case FilterDimension::SUBBRAND: return "Subbrand";
            case FilterDimension::PRODUK: return "Produk";
            case FilterDimension::KABUPATEN: return "Kabupaten";
            case FilterDimension::KECAMATAN: return "Kecamatan";
            case FilterDimension::TIPE_OUTLET: return "Tipe Outlet";
            case FilterDimension::CHANNEL: return "Channel";
        }
        return "Filter";
    };

    for (const auto& kv : filter.selections) {
        if (kv.second.empty()) continue;
        std::ostringstream oss;
        oss << dimLabel(kv.first) << ": ";
        int c = 0;
        for (const auto& v : kv.second) {
            if (c > 0 && c < 2) oss << ", ";
            if (c < 2) oss << v;
            ++c;
        }
        if (c > 2) oss << " +" << (c - 2);
        parts.push_back(oss.str());
    }

    if (parts.empty()) return "Semua Data Aktif";
    std::ostringstream out;
    for (size_t i = 0; i < parts.size(); ++i) {
        if (i > 0) out << " · ";
        out << parts[i];
    }
    return out.str();
}

} // namespace m245
