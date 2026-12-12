#pragma once

#include "engine/M245Models.h"
#include <istream>
#include <string>
#include <vector>

namespace m245 {

class M245Parser {
public:
    static ParseResult parseFile(const std::string& filePath, const std::string& fileId);
    static ParseResult parseStream(std::istream& input, const std::string& fileName, const std::string& fileId);
    static ParseResult parseString(const std::string& content, const std::string& fileName, const std::string& fileId);

    // Realistic Indonesian FMCG demo dataset spanning 4 months (populates 5W, 13W, LM benchmarks)
    static void generateDemoDataset(
        std::vector<TransactionRecord>& outTransactions,
        std::vector<OutletMasterRecord>& outOutlets
    );

    static double parseNumber(const std::string& raw);
    static std::string normalizeDate(const std::string& raw);
    static int extractCartonSize(const std::string& kemasan);
};

} // namespace m245
