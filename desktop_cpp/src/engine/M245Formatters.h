#pragma once

#include <algorithm>
#include <cctype>
#include <cmath>
#include <cstdint>
#include <iomanip>
#include <sstream>
#include <string>

namespace m245::fmt {

inline std::string trim(const std::string& s) {
    size_t start = 0;
    while (start < s.size() && std::isspace(static_cast<unsigned char>(s[start]))) {
        ++start;
    }
    size_t end = s.size();
    while (end > start && std::isspace(static_cast<unsigned char>(s[end - 1]))) {
        --end;
    }
    return s.substr(start, end - start);
}

inline std::string toLower(const std::string& s) {
    std::string out = s;
    std::transform(out.begin(), out.end(), out.begin(), [](unsigned char c) {
        return static_cast<char>(std::tolower(c));
    });
    return out;
}

inline std::string toUpper(const std::string& s) {
    std::string out = s;
    std::transform(out.begin(), out.end(), out.begin(), [](unsigned char c) {
        return static_cast<char>(std::toupper(c));
    });
    return out;
}

inline std::string normKey(const std::string& s) {
    std::string out;
    out.reserve(s.size());
    for (unsigned char c : s) {
        if (std::isalnum(c)) {
            out.push_back(static_cast<char>(std::tolower(c)));
        }
    }
    return out;
}

inline bool containsIgnoreCase(const std::string& haystack, const std::string& needle) {
    if (needle.empty()) return true;
    return toLower(haystack).find(toLower(needle)) != std::string::npos;
}

inline std::string fmtInt(int64_t value) {
    bool neg = value < 0;
    uint64_t absVal = neg ? static_cast<uint64_t>(-(value + 1)) + 1ULL : static_cast<uint64_t>(value);
    std::string digits = std::to_string(absVal);
    std::string grouped;
    grouped.reserve(digits.size() + digits.size() / 3 + 1);
    int count = 0;
    for (int i = static_cast<int>(digits.size()) - 1; i >= 0; --i) {
        if (count > 0 && count % 3 == 0) {
            grouped.push_back('.');
        }
        grouped.push_back(digits[static_cast<size_t>(i)]);
        ++count;
    }
    if (neg) grouped.push_back('-');
    std::reverse(grouped.begin(), grouped.end());
    return grouped;
}

inline std::string fmtDec1(double value) {
    if (!std::isfinite(value)) return "—";
    std::ostringstream oss;
    oss << std::fixed << std::setprecision(1) << value;
    std::string s = oss.str();
    std::replace(s.begin(), s.end(), '.', ',');
    return s;
}

inline std::string fmtPct(double value) {
    if (!std::isfinite(value)) return "0,0%";
    return fmtDec1(value) + "%";
}

inline std::string compactRp(double value) {
    if (!std::isfinite(value)) return "Rp 0";
    bool neg = value < 0.0;
    double absVal = std::abs(value);
    std::string prefix = neg ? "-Rp " : "Rp ";
    if (absVal >= 1e9) {
        return prefix + fmtDec1(absVal / 1e9) + " M";
    }
    if (absVal >= 1e6) {
        return prefix + fmtDec1(absVal / 1e6) + " jt";
    }
    if (absVal >= 1e3) {
        return prefix + fmtInt(static_cast<int64_t>(std::llround(absVal)));
    }
    return prefix + fmtInt(static_cast<int64_t>(std::llround(absVal)));
}

inline std::string makeOutletKey(const std::string& outletNo, const std::string& outletName) {
    std::string noNorm = normKey(outletNo);
    if (!noNorm.empty()) return "no:" + noNorm;
    std::string nameNorm = normKey(outletName);
    if (!nameNorm.empty()) return "nm:" + nameNorm;
    return "unknown";
}

} // namespace m245::fmt
