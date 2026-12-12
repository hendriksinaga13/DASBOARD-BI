#pragma once

#include "engine/M245Models.h"
#include <string>
#include <vector>

namespace m245 {

enum class ExportTabScope {
    OVERVIEW,
    OUTLET_SEMUA,
    OUTLET_AKTIF,
    OUTLET_BELUM,
    SALESMAN,
    PRODUK,
    INSIGHT
};

class M245AnalyticsEngine {
public:
    static DashboardSnapshot computeDashboard(
        const std::vector<TransactionRecord>& allTransactions,
        const std::vector<OutletMasterRecord>& allMasterOutlets,
        const FilterState& filter,
        int workingDaysHk = 25
    );

    static TableExportDocument buildExportDocument(
        ExportTabScope scope,
        const DashboardSnapshot& snapshot,
        const FilterState& filter,
        const std::string& generatedAtLabel
    );
};

} // namespace m245
