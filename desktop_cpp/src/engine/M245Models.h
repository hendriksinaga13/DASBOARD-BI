#pragma once

#include <cstdint>
#include <map>
#include <set>
#include <string>
#include <vector>

namespace m245 {

// ---------------------------------------------------------------------------
// Core Persistent Entities (Mirroring M245 Android Room Schema)
// ---------------------------------------------------------------------------

struct TransactionRecord {
    int64_t id = 0;
    std::string fileId;
    std::string day;        // YYYY-MM-DD
    std::string periode;    // YYYY-MM
    std::string week;       // e.g. W01..W53 or raw week label
    std::string invoice;
    std::string tt;         // "F" (Faktur) or "R" (Return)
    std::string salesman;
    std::string salesTeam;
    std::string rayon;
    std::string outletNo;
    std::string outletName;
    std::string outletKey;  // normalized key for joining LBP <-> DMP
    std::string tipe;
    std::string pcode;
    std::string product;
    std::string kemasan;
    int isiPerCarton = 1;
    std::string subbrand;
    std::string divisi;
    double qtyPcs = 0.0;
    double qtyCarton = 0.0;
    double amount = 0.0;    // Gross faktur amount (unsigned magnitude)
    double disc = 0.0;
    double disc1kh = 0.0;
    double proAmount = 0.0;
    double total = 0.0;
    std::string channel;
    std::string kabupaten;
    std::string kecamatan;
    std::string kelurahan;

    // Canonical omset = Neto (total after discounts); falls back to gross amount when no total.
    double signedOmset() const {
        const double net = (total > 1e-9) ? total : amount;
        return (tt == "F") ? net : -net;
    }

    double signedCarton() const {
        return (tt == "F") ? qtyCarton : -qtyCarton;
    }
};

struct OutletMasterRecord {
    int64_t id = 0;
    std::string fileId;
    std::string outletNo;
    std::string name;
    std::string outletKey;
    std::string alamat;
    std::string rayon;
    std::string kabupaten;
    std::string kecamatan;
    std::string kelurahan;
    std::string tipe;
    std::string grup;
    std::string channel;
    std::string salesman;
    std::string salesTeam;
    double kreditLimit = 0.0;
};

struct UploadedFileRecord {
    std::string fileId;
    std::string fileName;
    std::string fileType;   // "LBP" or "DMP"
    int rowCount = 0;
    int errorCount = 0;
    std::string monthsCsv;
    int64_t sizeBytes = 0;
    std::string importedAt;
};

struct ParseError {
    std::string fileName;
    int line = 0;
    std::string reason;
    std::string raw;
};

enum class DetectedFileType {
    UNKNOWN,
    LBP,
    DMP
};

struct ParseResult {
    DetectedFileType fileType = DetectedFileType::UNKNOWN;
    std::vector<TransactionRecord> transactions;
    std::vector<OutletMasterRecord> outlets;
    std::vector<std::string> months;
    std::vector<ParseError> errors;
    int totalLinesRead = 0;
};

// ---------------------------------------------------------------------------
// Multi-Dimensional Filter State
// ---------------------------------------------------------------------------

enum class FilterDimension {
    PERIODE,
    WEEK,
    TANGGAL,
    RAYON,
    SALESMAN,
    SALES_TEAM,
    DIVISI,
    SUBBRAND,
    PRODUK,
    KABUPATEN,
    KECAMATAN,
    TIPE_OUTLET,
    CHANNEL
};

enum class TransTypeFilter {
    ALL,
    FAKTUR,
    RETURN_ONLY
};

struct FilterState {
    std::string fromDate;   // YYYY-MM-DD (inclusive)
    std::string toDate;     // YYYY-MM-DD (inclusive)
    TransTypeFilter transType = TransTypeFilter::ALL;
    std::string query;
    std::set<std::string> activeMonths;
    std::map<FilterDimension, std::set<std::string>> selections;

    int activeFilterCount() const {
        int count = 0;
        if (!fromDate.empty() || !toDate.empty()) count++;
        if (transType != TransTypeFilter::ALL) count++;
        if (!query.empty()) count++;
        for (const auto& kv : selections) {
            if (!kv.second.empty()) count++;
        }
        return count;
    }
};

// ---------------------------------------------------------------------------
// Analytics Output Models (KPI, 5W/13W/LM Benchmarks, Tables & Insights)
// ---------------------------------------------------------------------------

struct KpiSummary {
    double omset = 0.0;
    double grossFaktur = 0.0;
    double grossReturn = 0.0;
    double qtyCarton = 0.0;
    int oa = 0;                 // Outlet Aktif
    int masterCount = 0;        // Master Outlet DMP (filtered)
    int notYetCount = 0;        // Master outlets without active transaction
    double coveragePct = 0.0;
    int invoices = 0;
    int activeDays = 0;
    double efektifCall = 0.0;   // Invoices / active days
    int lines = 0;
    double retRatePct = 0.0;
};

enum class OutletHealthStatus {
    TERCAPAI,
    DI_BAWAH_TARGET,
    BELUM_TRANSAKSI
};

inline std::string outletHealthLabel(OutletHealthStatus s) {
    switch (s) {
        case OutletHealthStatus::TERCAPAI: return "Tercapai";
        case OutletHealthStatus::DI_BAWAH_TARGET: return "Di Bawah Target";
        case OutletHealthStatus::BELUM_TRANSAKSI: return "Belum Transaksi";
    }
    return "—";
}

struct OutletMonitoringRow {
    std::string key;
    std::string outletNo;
    std::string name;
    std::string salesman;
    std::string rayon;
    std::string kabupaten;
    std::string tipe;
    OutletHealthStatus healthStatus = OutletHealthStatus::BELUM_TRANSAKSI;
    double avg5wOmset = 0.0;
    double avg13wOmset = 0.0;
    double avgLmOmset = 0.0;
    double targetOmset = 0.0;
    double pacingTargetOmset = 0.0;
    double pacingGapOmset = 0.0;
    double capaiOmset = 0.0;
    double gapOmset = 0.0;
    double achievementPct = 0.0;
    double capaiCarton = 0.0;
    int elapsedHk = 0;
    int targetHk = 25;
    std::string lastOrderDate;
    bool isNotYet = false;
};

struct SalesmanRow {
    std::string salesman;
    double omset = 0.0;
    double sharePct = 0.0;
    double qtyCarton = 0.0;
    int oa = 0;
    double efektifCall = 0.0;
    int invoices = 0;
    int lineCount = 0;
    double avg5wOmset = 0.0;
    double avg13wOmset = 0.0;
    double avgLmOmset = 0.0;
};

struct ProductRow {
    std::string pcode;
    std::string product;
    std::string subbrand;
    std::string divisi;
    std::string kemasan;
    double qtyCarton = 0.0;
    double omset = 0.0;
    double sharePct = 0.0;
    double avg5wOmset = 0.0;
    double avg13wOmset = 0.0;
    double avgLmOmset = 0.0;
    int lineCount = 0;
};

struct ChannelShareRow {
    std::string label;
    double omset = 0.0;
    double sharePct = 0.0;
};

struct RegionRow {
    std::string kabupaten;
    double omset = 0.0;
    double sharePct = 0.0;
    int oa = 0;
    int lineCount = 0;
};

enum class InsightSeverity {
    KRITIS,
    PERHATIAN,
    PELUANG
};

inline std::string insightSeverityLabel(InsightSeverity s) {
    switch (s) {
        case InsightSeverity::KRITIS: return "Kritis";
        case InsightSeverity::PERHATIAN: return "Perhatian";
        case InsightSeverity::PELUANG: return "Peluang";
    }
    return "Info";
}

struct InsightItem {
    InsightSeverity severity = InsightSeverity::PERHATIAN;
    std::string category;
    std::string title;
    std::string metricBadge;
    std::string analysis;
    std::string recommendation;
};

struct DashboardSnapshot {
    int totalRawRows = 0;
    int filteredRowCount = 0;
    std::vector<std::string> allMonths;
    std::map<FilterDimension, std::vector<std::string>> availableOptions;

    KpiSummary kpi;
    std::vector<ChannelShareRow> channels;
    std::vector<RegionRow> regions;
    std::vector<OutletMonitoringRow> outletSemua;
    std::vector<OutletMonitoringRow> outletAktif;
    std::vector<OutletMonitoringRow> outletBelum;
    std::vector<SalesmanRow> salesmanTable;
    std::vector<ProductRow> productTable;
    std::vector<InsightItem> insights;
};

// ---------------------------------------------------------------------------
// Unified Active-Page Table Export Document (PNG / PDF / CSV)
// ---------------------------------------------------------------------------

struct TableCell {
    std::string displayText;
    bool isNumeric = false;
    bool isPercent = false;
    double numericValue = 0.0;
};

struct TableExportDocument {
    std::string fileSlug;
    std::string title;
    std::string subtitle;
    std::string filterSummary;
    std::string generatedAtLabel;
    std::vector<std::pair<std::string, std::string>> kpis;
    std::vector<std::string> headers;
    std::vector<std::vector<TableCell>> rows;
};

} // namespace m245
