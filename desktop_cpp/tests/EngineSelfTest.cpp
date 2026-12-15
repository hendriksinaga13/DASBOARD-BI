#include "engine/M245AnalyticsEngine.h"
#include "engine/M245FilterEngine.h"
#include "engine/M245Formatters.h"
#include "engine/M245Parser.h"

#include <cassert>
#include <cmath>
#include <iostream>

static bool approxEqual(double a, double b, double eps = 1e-2) {
    return std::abs(a - b) <= eps;
}

int main() {
    using namespace m245;

    // 1. Test Indonesian/English number & date & carton parser
    assert(approxEqual(M245Parser::parseNumber("1.250.000,50"), 1250000.50));
    assert(approxEqual(M245Parser::parseNumber("1,250,000.50"), 1250000.50));
    assert(approxEqual(M245Parser::parseNumber("450.000"), 450000.0));
    assert(M245Parser::normalizeDate("15/12/2026") == "2026-12-15");
    assert(M245Parser::normalizeDate("2026-12-15") == "2026-12-15");
    assert(M245Parser::extractCartonSize("CAR/24") == 24);
    assert(M245Parser::extractCartonSize("car / 36") == 36);
    // Parser alignment with Android M245ValueParser
    assert(approxEqual(M245Parser::parseNumber("0.500"), 0.5, 1e-9));
    assert(approxEqual(M245Parser::parseNumber("(1.500)"), -1500.0));
    assert(approxEqual(M245Parser::parseNumber("2500-"), -2500.0));
    assert(approxEqual(M245Parser::parseNumber("1.5E+3"), 1500.0));
    assert(approxEqual(M245Parser::parseNumber("Rp 12.345,67"), 12345.67));
    assert(M245Parser::normalizeDate("31/02/2025") == "31/02/2025");
    assert(M245Parser::normalizeDate("29/02/2024") == "2024-02-29");
    assert(M245Parser::extractCartonSize("250ML") == 0);
    assert(M245Parser::extractCartonSize("CTN 12") == 12);
    assert(M245Parser::extractCartonSize("24") == 24);

    // 2. Test LBP pipe-delimited parsing (Faktur + Return)
    const std::string lbpSample =
        "Tanggal Faktur|Faktur|TransType|Salesman|Rayon|No Outlet|Nama Outlet|Tipe Outlet|Pcode|Nama Produk|Kemasan|Subbrand|Divisi|QtyPcs|Total|Channel|Kabupaten\n"
        "05/12/2026|INV-001|F|Andi|R01|OUT-1|Toko Makmur|Grosir|SKU-1|Biskuit Coklat|CAR/24|Krimo|Div 5|48|1.200.000|GT|Medan\n"
        "06/12/2026|RET-001|R|Andi|R01|OUT-1|Toko Makmur|Grosir|SKU-1|Biskuit Coklat|CAR/24|Krimo|Div 5|24|600.000|GT|Medan\n";

    ParseResult lbp = M245Parser::parseString(lbpSample, "sample_lbp.txt", "f1");
    assert(lbp.fileType == DetectedFileType::LBP);
    assert(lbp.transactions.size() == 2);
    assert(lbp.transactions[0].tt == "F");
    assert(lbp.transactions[1].tt == "R");
    assert(approxEqual(lbp.transactions[0].qtyCarton, 2.0));
    assert(approxEqual(lbp.transactions[0].signedOmset() + lbp.transactions[1].signedOmset(), 600000.0));

    // 3. Test DMP semicolon-delimited parsing
    const std::string dmpSample =
        "Kode Outlet;Nama Outlet;Alamat;Rayon;Kabupaten;Tipe Outlet;Channel;Salesman;Kredit Limit\n"
        "OUT-1;Toko Makmur;Jl. Merdeka 1;R01;Medan;Grosir;GT;Andi;25.000.000\n"
        "OUT-2;Toko Belum Order;Jl. Sudirman 2;R01;Medan;Retail;GT;Andi;10.000.000\n";

    ParseResult dmp = M245Parser::parseString(dmpSample, "sample_dmp.csv", "f2");
    assert(dmp.fileType == DetectedFileType::DMP);
    assert(dmp.outlets.size() == 2);

    // 4. Test Analytics Engine on parsed LBP + DMP
    FilterState emptyFilter;
    DashboardSnapshot snap = M245AnalyticsEngine::computeDashboard(lbp.transactions, dmp.outlets, emptyFilter);
    assert(approxEqual(snap.kpi.omset, 600000.0));
    assert(approxEqual(snap.kpi.qtyCarton, 1.0));
    assert(snap.kpi.oa == 1);
    assert(snap.kpi.masterCount == 2);
    assert(snap.kpi.notYetCount == 1);
    assert(approxEqual(snap.kpi.coveragePct, 50.0));
    assert(approxEqual(snap.kpi.retRatePct, 50.0));
    assert(snap.outletAktif.size() == 1);
    assert(snap.outletBelum.size() == 1);
    assert(snap.salesmanTable.size() == 1);
    assert(snap.productTable.size() == 1);
    assert(!snap.insights.empty());

    // 5. Test Full 4-Month Demo Dataset + 5W/13W/LM Benchmarks + 16/11/12-Column Export Docs
    std::vector<TransactionRecord> demoTx;
    std::vector<OutletMasterRecord> demoOutlets;
    M245Parser::generateDemoDataset(demoTx, demoOutlets);

    FilterState decFilter;
    decFilter.activeMonths.insert("2026-12");
    DashboardSnapshot demoSnap = M245AnalyticsEngine::computeDashboard(demoTx, demoOutlets, decFilter);
    assert(demoSnap.allMonths.size() == 4);
    assert(demoSnap.outletAktif.size() == 8);
    assert(demoSnap.outletBelum.size() == 2);
    assert(demoSnap.outletSemua.size() == 10);
    assert(demoSnap.outletSemua.front().avg5wOmset > 0.0);
    assert(demoSnap.outletSemua.front().avg13wOmset > 0.0);
    assert(demoSnap.outletSemua.front().avgLmOmset > 0.0);
    assert(demoSnap.outletSemua.front().pacingTargetOmset > 0.0);

    TableExportDocument outletDoc = M245AnalyticsEngine::buildExportDocument(
        ExportTabScope::OUTLET_SEMUA, demoSnap, decFilter, "11 Des 2026, 12:00");
    assert(outletDoc.headers.size() == 17);
    assert(outletDoc.rows.size() == 10);

    TableExportDocument salesDoc = M245AnalyticsEngine::buildExportDocument(
        ExportTabScope::SALESMAN, demoSnap, decFilter, "11 Des 2026, 12:00");
    assert(salesDoc.headers.size() == 11);
    assert(salesDoc.rows.size() == 4);

    TableExportDocument prodDoc = M245AnalyticsEngine::buildExportDocument(
        ExportTabScope::PRODUK, demoSnap, decFilter, "11 Des 2026, 12:00");
    assert(prodDoc.headers.size() == 12);
    assert(prodDoc.rows.size() == 6);

    std::cout << "M245 C++17 Core Engine Self-Test PASSED! "
              << "(Omset Des: " << fmt::compactRp(demoSnap.kpi.omset)
              << ", OA: " << demoSnap.kpi.oa << "/" << demoSnap.kpi.masterCount
              << ", Insights: " << demoSnap.insights.size() << ")\n";
    return 0;
}
