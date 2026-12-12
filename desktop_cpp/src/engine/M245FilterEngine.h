#pragma once

#include "engine/M245Models.h"
#include <map>
#include <string>
#include <vector>

namespace m245 {

class M245FilterEngine {
public:
    static std::string extractFromTransaction(const TransactionRecord& tx, FilterDimension dim);
    static std::string extractFromOutlet(const OutletMasterRecord& outlet, FilterDimension dim);

    static bool isTimeDimension(FilterDimension dim);
    static bool isProductDimension(FilterDimension dim);

    static bool matchTransaction(
        const TransactionRecord& tx,
        const FilterState& filter,
        bool ignoreTimeFilters = false
    );

    static bool matchOutlet(
        const OutletMasterRecord& outlet,
        const FilterState& filter
    );

    static std::map<FilterDimension, std::vector<std::string>> buildAvailableOptions(
        const std::vector<TransactionRecord>& transactions,
        const std::vector<OutletMasterRecord>& outlets
    );

    static std::string describeFilterSummary(
        const FilterState& filter,
        const std::vector<std::string>& allMonths
    );
};

} // namespace m245
