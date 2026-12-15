#include "engine/M245Parser.h"
#include "engine/M245Formatters.h"

#include <algorithm>
#include <cmath>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <fstream>
#include <map>
#include <set>
#include <sstream>

namespace m245 {

namespace {

const std::map<std::string, std::vector<std::string>>& lbpAliases() {
    static const std::map<std::string, std::vector<std::string>> kAliases = {
        {"date",         {"tanggal faktur", "tanggal", "tgl faktur", "tgl", "date"}},
        {"invoice",      {"faktur", "no faktur", "nomor faktur", "invoice"}},
        {"transtype",    {"transtype", "trans type", "tipe transaksi", "tt"}},
        {"salesman",     {"salesman", "nama salesman", "sales"}},
        {"salesteam",    {"sales team", "team", "tim sales"}},
        {"rayon",        {"rayon", "nama rayon", "namarayon", "kode rayon", "koderayon", "wilayah", "area", "area sales", "region", "distrik", "cluster", "zona", "sub area", "subrayon"}},
        {"outletno",     {"no outlet", "kode outlet", "kode pelanggan", "kodeoutlet"}},
        {"outlet",       {"nama outlet", "outlet", "nama toko", "customer", "namaoutlet"}},
        {"tipe",         {"tipe outlet", "tipe", "type outlet", "namaclass", "class", "outlet class", "kodeclass"}},
        {"pcode",        {"pcode", "kode produk", "sku"}},
        {"product",      {"nama produk", "produk", "product"}},
        {"kemasan",      {"kemasan", "packaging", "isi per karton"}},
        {"subbrandname", {"subbrandname", "sub brand name", "nama subbrand", "subbrand", "subrand"}},
        {"divisi",       {"divisi", "division", "kategori"}},
        {"qty",          {"qtypcs", "qty", "quantity", "jumlah", "pcs"}},
        {"amount",       {"amount", "gross", "nilai bruto", "harga bruto"}},
        {"disc",         {"disc", "diskon"}},
        {"disc1kh",      {"disc1kh", "disc 1kh"}},
        {"proamount",    {"proamount", "promo amount", "promo"}},
        {"total",        {"total", "net", "net sales"}},
        {"channel",      {"channel", "kanal"}},
        {"kabupaten",    {"kabupaten", "kab", "kota"}},
        {"kecamatan",    {"kecamatan", "kec"}},
        {"kelurahan",    {"kelurahan", "desa"}},
        {"week",         {"week", "minggu"}},
        {"periode",      {"periode", "period"}}
    };
    return kAliases;
}

const std::map<std::string, std::vector<std::string>>& dmpAliases() {
    static const std::map<std::string, std::vector<std::string>> kAliases = {
        {"outletno",    {"no outlet", "kode outlet", "kode pelanggan", "kodeoutlet"}},
        {"outlet",      {"nama outlet", "outlet", "nama toko", "customer", "namaoutlet"}},
        {"alamat",      {"alamat", "address"}},
        {"rayon",       {"rayon", "nama rayon", "namarayon", "kode rayon", "koderayon", "wilayah", "area", "area sales", "region", "distrik", "cluster", "zona", "sub area", "subrayon"}},
        {"kabupaten",   {"kabupaten", "kab", "kota"}},
        {"kecamatan",   {"kecamatan", "kec"}},
        {"kelurahan",   {"kelurahan", "desa"}},
        {"tipe",        {"namaclass", "kodeclass", "tipe outlet", "tipe", "type outlet", "class", "outlet class"}},
        {"grup",        {"grup outlet", "grup", "namakodegroupoutlet"}},
        {"channel",     {"channel", "kanal", "namachannel"}},
        {"salesman",    {"salesman", "sales", "nama sales"}},
        {"salesteam",   {"sales team", "team sales", "namateam"}},
        {"kreditlimit", {"kredit limit", "credit limit", "limitkredit"}}
    };
    return kAliases;
}

std::string stripBom(const std::string& line) {
    if (line.size() >= 3 &&
        static_cast<unsigned char>(line[0]) == 0xEF &&
        static_cast<unsigned char>(line[1]) == 0xBB &&
        static_cast<unsigned char>(line[2]) == 0xBF) {
        return line.substr(3);
    }
    return line;
}

char detectDelimiter(const std::string& line) {
    const char candidates[] = {'|', ';', '\t', ','};
    char best = '|';
    int bestCount = 0;
    for (char c : candidates) {
        int count = static_cast<int>(std::count(line.begin(), line.end(), c));
        if (count > bestCount) {
            bestCount = count;
            best = c;
        }
    }
    return best;
}

std::vector<std::string> splitCsvLine(const std::string& line, char delim) {
    std::vector<std::string> out;
    out.reserve(28);
    std::string cur;
    bool inQuotes = false;
    for (size_t i = 0; i < line.size(); ++i) {
        char c = line[i];
        if (inQuotes) {
            if (c == '"') {
                if (i + 1 < line.size() && line[i + 1] == '"') {
                    cur.push_back('"');
                    ++i;
                } else {
                    inQuotes = false;
                }
            } else {
                cur.push_back(c);
            }
        } else {
            if (c == '"') {
                inQuotes = true;
            } else if (c == delim) {
                out.push_back(fmt::trim(cur));
                cur.clear();
            } else if (c != '\r') {
                cur.push_back(c);
            }
        }
    }
    out.push_back(fmt::trim(cur));
    return out;
}

std::map<std::string, int> mapHeaders(
    const std::vector<std::string>& cols,
    const std::map<std::string, std::vector<std::string>>& aliases
) {
    std::map<std::string, std::string> normToCanonical;
    for (const auto& kv : aliases) {
        for (const auto& alias : kv.second) {
            normToCanonical[fmt::normKey(alias)] = kv.first;
        }
    }
    std::map<std::string, int> mapping;
    for (size_t i = 0; i < cols.size(); ++i) {
        std::string nk = fmt::normKey(cols[i]);
        auto it = normToCanonical.find(nk);
        if (it != normToCanonical.end() && mapping.find(it->second) == mapping.end()) {
            mapping[it->second] = static_cast<int>(i);
        }
    }
    return mapping;
}

std::string cellAt(const std::vector<std::string>& cols, const std::map<std::string, int>& headerMap, const std::string& key) {
    auto it = headerMap.find(key);
    if (it == headerMap.end()) return "";
    int idx = it->second;
    if (idx < 0 || idx >= static_cast<int>(cols.size())) return "";
    return fmt::trim(cols[static_cast<size_t>(idx)]);
}

bool isLeapYear(int y) {
    return (y % 4 == 0 && y % 100 != 0) || (y % 400 == 0);
}

int daysInMonth(int y, int m) {
    static const int kDays[12] = {31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31};
    if (m < 1 || m > 12) return 0;
    return (m == 2 && isLeapYear(y)) ? 29 : kDays[m - 1];
}

// Days since 1970-01-01 (proleptic Gregorian), Howard Hinnant's algorithm.
long daysFromCivil(int y, int m, int d) {
    y -= m <= 2 ? 1 : 0;
    const long era = (y >= 0 ? y : y - 399) / 400;
    const long yoe = static_cast<long>(y) - era * 400;
    const long doy = (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;
    const long doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
    return era * 146097 + doe - 719468;
}

// ISO weekday: Monday=1 .. Sunday=7
int isoWeekday(long days) {
    long wd = (days + 3) % 7; // 1970-01-01 was a Thursday (index 3 with Monday=0)
    if (wd < 0) wd += 7;
    return static_cast<int>(wd) + 1;
}

int isoWeeksInYear(int y) {
    const int jan1 = isoWeekday(daysFromCivil(y, 1, 1));
    return (jan1 == 4 || (jan1 == 3 && isLeapYear(y))) ? 53 : 52;
}

std::string deriveWeekFromDate(const std::string& ymd) {
    if (ymd.size() < 10) return "W01";
    int y = std::atoi(ymd.substr(0, 4).c_str());
    int m = std::atoi(ymd.substr(5, 2).c_str());
    int d = std::atoi(ymd.substr(8, 2).c_str());
    if (daysInMonth(y, m) == 0 || d < 1 || d > daysInMonth(y, m)) return "W01";
    const long days = daysFromCivil(y, m, d);
    const int ordinal = static_cast<int>(days - daysFromCivil(y, 1, 1)) + 1;
    int wk = (ordinal - isoWeekday(days) + 10) / 7;
    if (wk < 1) {
        wk = isoWeeksInYear(y - 1);
    } else if (wk > isoWeeksInYear(y)) {
        wk = 1;
    }
    char buf[16];
    std::snprintf(buf, sizeof(buf), "W%02d", wk);
    return std::string(buf);
}

} // namespace

double M245Parser::parseNumber(const std::string& raw) {
    // Mirrors Android M245ValueParser.toNum: currency/space stripping, (100) and 100- negatives,
    // scientific notation, ID/EN separators and "0.500" decimal vs "450.000" thousands.
    std::string s = fmt::trim(raw);
    if (s.empty() || s == "-" || s == "\xE2\x80\x94" || s == "\xE2\x80\x93") return 0.0;

    std::string cleaned;
    cleaned.reserve(s.size());
    for (char c : s) {
        if (std::isdigit(static_cast<unsigned char>(c)) || c == '-' || c == '+' || c == '.' || c == ',' ||
            c == '(' || c == ')' || c == 'e' || c == 'E') {
            cleaned.push_back(c);
        }
    }
    // Drop leading letters such as the 'e' of a stray currency word.
    while (!cleaned.empty() && (cleaned.front() == 'e' || cleaned.front() == 'E')) cleaned.erase(cleaned.begin());
    if (cleaned.empty()) return 0.0;

    bool neg = false;
    if (cleaned.size() > 2 && cleaned.front() == '(' && cleaned.back() == ')') {
        neg = true;
        cleaned = cleaned.substr(1, cleaned.size() - 2);
    }
    cleaned.erase(std::remove(cleaned.begin(), cleaned.end(), '('), cleaned.end());
    cleaned.erase(std::remove(cleaned.begin(), cleaned.end(), ')'), cleaned.end());
    if (cleaned.size() > 1 && cleaned.back() == '-') {
        neg = true;
        cleaned.pop_back();
    }
    if (!cleaned.empty() && cleaned.front() == '-') {
        neg = true;
        cleaned.erase(cleaned.begin());
    } else if (!cleaned.empty() && cleaned.front() == '+') {
        cleaned.erase(cleaned.begin());
    }
    if (cleaned.empty()) return 0.0;

    const bool scientific = cleaned.find_first_of("eE") != std::string::npos;
    if (scientific) {
        std::replace(cleaned.begin(), cleaned.end(), ',', '.');
    } else {
        cleaned.erase(std::remove(cleaned.begin(), cleaned.end(), 'e'), cleaned.end());
        size_t lastDot = cleaned.find_last_of('.');
        size_t lastComma = cleaned.find_last_of(',');
        auto normalizeSingle = [](std::string& str, char sep) {
            const int count = static_cast<int>(std::count(str.begin(), str.end(), sep));
            if (count > 1) {
                str.erase(std::remove(str.begin(), str.end(), sep), str.end());
                return;
            }
            const size_t pos = str.find(sep);
            std::string intPart = str.substr(0, pos);
            std::string frac = str.substr(pos + 1);
            const bool intNonZero = intPart.find_first_not_of('0') != std::string::npos;
            if (frac.size() == 3 && intNonZero) {
                str = intPart + frac;      // thousands separator
            } else {
                str = intPart + "." + frac; // decimal separator
            }
        };
        if (lastDot != std::string::npos && lastComma != std::string::npos) {
            if (lastComma > lastDot) {
                cleaned.erase(std::remove(cleaned.begin(), cleaned.end(), '.'), cleaned.end());
                std::replace(cleaned.begin(), cleaned.end(), ',', '.');
            } else {
                cleaned.erase(std::remove(cleaned.begin(), cleaned.end(), ','), cleaned.end());
            }
        } else if (lastComma != std::string::npos) {
            normalizeSingle(cleaned, ',');
        } else if (lastDot != std::string::npos) {
            normalizeSingle(cleaned, '.');
        }
    }

    try {
        size_t used = 0;
        double v = std::stod(cleaned, &used);
        if (used != cleaned.size() || !std::isfinite(v)) return 0.0;
        return neg ? -std::abs(v) : v;
    } catch (...) {
        return 0.0;
    }
}

std::string M245Parser::normalizeDate(const std::string& raw) {
    std::string s = fmt::trim(raw);
    if (s.empty()) return "";

    // Split numeric parts (up to 3)
    std::vector<int> nums;
    int cur = -1;
    for (char c : s) {
        if (std::isdigit(static_cast<unsigned char>(c))) {
            if (cur < 0) cur = 0;
            if (cur < 100000) cur = cur * 10 + (c - '0');
        } else if (cur >= 0) {
            nums.push_back(cur);
            cur = -1;
            if (nums.size() == 3) break;
        }
    }
    if (cur >= 0 && nums.size() < 3) nums.push_back(cur);
    if (nums.size() < 3) return s;

    int y = 0, m = 0, d = 0;
    if (nums[0] >= 1900) {
        // YYYY-MM-DD
        y = nums[0];
        m = nums[1];
        d = nums[2];
    } else {
        // DD/MM/YYYY or DD-MM-YY
        d = nums[0];
        m = nums[1];
        y = nums[2] < 100 ? (2000 + nums[2]) : nums[2];
    }
    // Calendar-valid only (rejects 31/02, 29/02 on non-leap years, etc.)
    if (m < 1 || m > 12 || d < 1 || d > daysInMonth(y, m)) return s;
    char buf[16];
    std::snprintf(buf, sizeof(buf), "%04d-%02d-%02d", y, m, d);
    return std::string(buf);
}

int M245Parser::extractCartonSize(const std::string& kemasan) {
    // Mirrors Android M245ValueParser.parseCartonFactor: only an explicit carton token
    // (CAR/CTN/KRT/KARTON/DUS/BOX followed by a number) defines pcs-per-carton.
    // Returns 0 when unknown so callers never derive cartons from e.g. "250ML".
    std::string up = fmt::toUpper(kemasan);
    static const char* kTokens[] = {"KARTON", "CAR", "CTN", "KRT", "DUS", "BOX"};
    for (const char* token : kTokens) {
        size_t pos = up.find(token);
        while (pos != std::string::npos) {
            size_t i = pos + std::strlen(token);
            while (i < up.size() && (up[i] == ' ' || up[i] == '/' || up[i] == ':' || up[i] == '-' ||
                                     up[i] == 'X' || up[i] == '=' || up[i] == '.')) {
                ++i;
            }
            int val = 0;
            bool any = false;
            while (i < up.size() && std::isdigit(static_cast<unsigned char>(up[i]))) {
                if (val < 100000) val = val * 10 + (up[i] - '0');
                any = true;
                ++i;
            }
            if (any && val > 0) return val;
            pos = up.find(token, pos + 1);
        }
    }
    // Pure numeric kemasan such as "24" is treated as pcs-per-carton.
    std::string trimmed = fmt::trim(up);
    if (!trimmed.empty() && std::all_of(trimmed.begin(), trimmed.end(), [](char c) {
            return std::isdigit(static_cast<unsigned char>(c));
        })) {
        int v = std::atoi(trimmed.c_str());
        if (v > 0 && v <= 10000) return v;
    }
    return 0;
}

ParseResult M245Parser::parseFile(const std::string& filePath, const std::string& fileId) {
    std::ifstream ifs(filePath, std::ios::in | std::ios::binary);
    if (!ifs.is_open()) {
        ParseResult fail;
        fail.errors.push_back({filePath, 0, "Tidak dapat membuka file", ""});
        return fail;
    }
    size_t slash = filePath.find_last_of("/\\");
    std::string fileName = (slash == std::string::npos) ? filePath : filePath.substr(slash + 1);
    return parseStream(ifs, fileName, fileId);
}

ParseResult M245Parser::parseString(const std::string& content, const std::string& fileName, const std::string& fileId) {
    std::istringstream iss(content);
    return parseStream(iss, fileName, fileId);
}

ParseResult M245Parser::parseStream(std::istream& input, const std::string& fileName, const std::string& fileId) {
    ParseResult result;
    std::vector<std::string> lines;
    std::string line;
    bool first = true;
    while (std::getline(input, line)) {
        if (first) {
            line = stripBom(line);
            first = false;
        }
        if (!line.empty() && line.back() == '\r') line.pop_back();
        lines.push_back(line);
    }
    result.totalLinesRead = static_cast<int>(lines.size());
    if (lines.empty()) {
        result.errors.push_back({fileName, 0, "File kosong", ""});
        return result;
    }

    // Scan first 15 non-empty lines to detect header & LBP vs DMP
    int headerLineIdx = -1;
    char delim = '|';
    std::map<std::string, int> headerMap;
    DetectedFileType detected = DetectedFileType::UNKNOWN;

    int scanLimit = std::min<int>(static_cast<int>(lines.size()), 15);
    int bestScore = 0;
    for (int i = 0; i < scanLimit; ++i) {
        if (fmt::trim(lines[static_cast<size_t>(i)]).empty()) continue;
        char d = detectDelimiter(lines[static_cast<size_t>(i)]);
        auto cols = splitCsvLine(lines[static_cast<size_t>(i)], d);
        if (cols.size() < 3) continue;

        auto lbpMap = mapHeaders(cols, lbpAliases());
        auto dmpMap = mapHeaders(cols, dmpAliases());

        bool hasLbpSignals = lbpMap.count("invoice") || lbpMap.count("qty") || lbpMap.count("amount") || lbpMap.count("product") || lbpMap.count("total");
        int lbpScore = static_cast<int>(lbpMap.size()) + (hasLbpSignals ? 4 : 0);
        int dmpScore = static_cast<int>(dmpMap.size()) + (dmpMap.count("alamat") || dmpMap.count("kreditlimit") || dmpMap.count("grup") ? 3 : 0);

        if (lbpScore >= dmpScore && lbpScore > bestScore && lbpMap.size() >= 3) {
            bestScore = lbpScore;
            headerLineIdx = i;
            delim = d;
            headerMap = std::move(lbpMap);
            detected = DetectedFileType::LBP;
        } else if (dmpScore > bestScore && dmpMap.size() >= 2) {
            bestScore = dmpScore;
            headerLineIdx = i;
            delim = d;
            headerMap = std::move(dmpMap);
            detected = DetectedFileType::DMP;
        }
    }

    if (headerLineIdx < 0 || detected == DetectedFileType::UNKNOWN) {
        result.errors.push_back({fileName, 1, "Header kolom LBP/DMP tidak dikenali", lines.front().substr(0, 120)});
        return result;
    }

    result.fileType = detected;
    std::set<std::string> monthSet;

    if (detected == DetectedFileType::LBP) {
        result.transactions.reserve(lines.size() - static_cast<size_t>(headerLineIdx));
        for (size_t i = static_cast<size_t>(headerLineIdx) + 1; i < lines.size(); ++i) {
            const std::string& rawLine = lines[i];
            if (fmt::trim(rawLine).empty()) continue;
            auto cols = splitCsvLine(rawLine, delim);
            if (cols.size() < 3) {
                result.errors.push_back({fileName, static_cast<int>(i) + 1, "Jumlah kolom terlalu sedikit", rawLine.substr(0, 120)});
                continue;
            }

            TransactionRecord tx;
            tx.fileId = fileId;
            tx.day = normalizeDate(cellAt(cols, headerMap, "date"));
            tx.periode = cellAt(cols, headerMap, "periode");
            if (tx.periode.empty() && tx.day.size() >= 7) {
                tx.periode = tx.day.substr(0, 7);
            }
            if (!tx.periode.empty()) monthSet.insert(tx.periode);

            tx.week = cellAt(cols, headerMap, "week");
            if (tx.week.empty() && !tx.day.empty()) {
                tx.week = deriveWeekFromDate(tx.day);
            }

            tx.invoice = cellAt(cols, headerMap, "invoice");
            tx.salesman = cellAt(cols, headerMap, "salesman");
            if (tx.salesman.empty()) tx.salesman = "—";
            tx.salesTeam = cellAt(cols, headerMap, "salesteam");
            tx.rayon = cellAt(cols, headerMap, "rayon");
            if (tx.rayon.empty()) tx.rayon = "—";
            tx.outletNo = cellAt(cols, headerMap, "outletno");
            tx.outletName = cellAt(cols, headerMap, "outlet");
            if (tx.outletName.empty()) tx.outletName = tx.outletNo.empty() ? "Outlet Tanpa Nama" : tx.outletNo;
            tx.outletKey = fmt::makeOutletKey(tx.outletNo, tx.outletName);
            tx.tipe = cellAt(cols, headerMap, "tipe");
            tx.pcode = cellAt(cols, headerMap, "pcode");
            tx.product = cellAt(cols, headerMap, "product");
            if (tx.product.empty()) tx.product = tx.pcode.empty() ? "Produk" : tx.pcode;
            tx.kemasan = cellAt(cols, headerMap, "kemasan");
            tx.isiPerCarton = extractCartonSize(tx.kemasan);
            tx.subbrand = cellAt(cols, headerMap, "subbrandname");
            tx.divisi = cellAt(cols, headerMap, "divisi");
            tx.channel = cellAt(cols, headerMap, "channel");
            if (tx.channel.empty()) tx.channel = "General Trade";
            tx.kabupaten = cellAt(cols, headerMap, "kabupaten");
            tx.kecamatan = cellAt(cols, headerMap, "kecamatan");
            tx.kelurahan = cellAt(cols, headerMap, "kelurahan");

            double rawQty = parseNumber(cellAt(cols, headerMap, "qty"));
            double rawAmt = parseNumber(cellAt(cols, headerMap, "amount"));
            double rawTot = parseNumber(cellAt(cols, headerMap, "total"));
            tx.disc = std::abs(parseNumber(cellAt(cols, headerMap, "disc")));
            tx.disc1kh = std::abs(parseNumber(cellAt(cols, headerMap, "disc1kh")));
            tx.proAmount = std::abs(parseNumber(cellAt(cols, headerMap, "proamount")));

            const bool hasTranstypeCol = headerMap.count("transtype") > 0;
            std::string rawTt = fmt::toUpper(cellAt(cols, headerMap, "transtype"));
            const double signal = (std::abs(rawTot) > 1e-6) ? rawTot : rawAmt;
            bool isReturn = false;
            if (hasTranstypeCol && !rawTt.empty()) {
                // Transtype is authoritative (same rule as Android isReturnType).
                isReturn = rawTt[0] == 'R';
            } else {
                isReturn = signal < 0.0 || rawQty < 0.0;
            }
            tx.tt = isReturn ? "R" : "F";
            tx.qtyPcs = std::abs(rawQty);
            tx.qtyCarton = tx.isiPerCarton > 0 ? tx.qtyPcs / static_cast<double>(tx.isiPerCarton) : 0.0;
            // amount = gross faktur magnitude; total = Neto magnitude (sign applied via tt).
            tx.amount = std::abs(rawAmt) > 1e-6 ? std::abs(rawAmt) : std::abs(rawTot);
            if (std::abs(rawTot) > 1e-6) {
                tx.total = std::abs(rawTot);
            } else {
                tx.total = std::max(0.0, std::abs(rawAmt) - tx.disc - tx.disc1kh - tx.proAmount);
            }

            result.transactions.push_back(std::move(tx));
        }
        result.months.assign(monthSet.begin(), monthSet.end());
    } else {
        result.outlets.reserve(lines.size() - static_cast<size_t>(headerLineIdx));
        for (size_t i = static_cast<size_t>(headerLineIdx) + 1; i < lines.size(); ++i) {
            const std::string& rawLine = lines[i];
            if (fmt::trim(rawLine).empty()) continue;
            auto cols = splitCsvLine(rawLine, delim);
            if (cols.size() < 2) {
                result.errors.push_back({fileName, static_cast<int>(i) + 1, "Baris DMP tidak lengkap", rawLine.substr(0, 120)});
                continue;
            }
            OutletMasterRecord o;
            o.fileId = fileId;
            o.outletNo = cellAt(cols, headerMap, "outletno");
            o.name = cellAt(cols, headerMap, "outlet");
            if (o.name.empty() && o.outletNo.empty()) continue;
            if (o.name.empty()) o.name = o.outletNo;
            o.outletKey = fmt::makeOutletKey(o.outletNo, o.name);
            o.alamat = cellAt(cols, headerMap, "alamat");
            o.rayon = cellAt(cols, headerMap, "rayon");
            o.kabupaten = cellAt(cols, headerMap, "kabupaten");
            o.kecamatan = cellAt(cols, headerMap, "kecamatan");
            o.kelurahan = cellAt(cols, headerMap, "kelurahan");
            o.tipe = cellAt(cols, headerMap, "tipe");
            o.grup = cellAt(cols, headerMap, "grup");
            o.channel = cellAt(cols, headerMap, "channel");
            if (o.channel.empty()) o.channel = "General Trade";
            o.salesman = cellAt(cols, headerMap, "salesman");
            o.salesTeam = cellAt(cols, headerMap, "salesteam");
            o.kreditLimit = parseNumber(cellAt(cols, headerMap, "kreditlimit"));
            result.outlets.push_back(std::move(o));
        }
    }

    return result;
}

void M245Parser::generateDemoDataset(
    std::vector<TransactionRecord>& outTransactions,
    std::vector<OutletMasterRecord>& outOutlets
) {
    outTransactions.clear();
    outOutlets.clear();

    struct SeedOutlet {
        const char* no;
        const char* name;
        const char* salesman;
        const char* rayon;
        const char* kab;
        const char* tipe;
        const char* channel;
    };
    const std::vector<SeedOutlet> seedOutlets = {
        {"OUT-001", "Toko Makmur Jaya",     "Andi Pratama",  "R01-Utara",   "Medan",        "Grosir",  "General Trade"},
        {"OUT-002", "Minimarket Sentosa",   "Andi Pratama",  "R01-Utara",   "Medan",        "MTI",     "Modern Trade"},
        {"OUT-003", "UD Sumber Rejeki",     "Budi Santoso",  "R02-Selatan", "Deli Serdang", "Grosir",  "General Trade"},
        {"OUT-004", "Toko Berkah Abadi",    "Budi Santoso",  "R02-Selatan", "Deli Serdang", "Retail",  "General Trade"},
        {"OUT-005", "Swalayan Prima Mart",  "Citra Lestari", "R03-Barat",   "Binjai",       "MTI",     "Modern Trade"},
        {"OUT-006", "Toko Harapan Baru",    "Citra Lestari", "R03-Barat",   "Binjai",       "Retail",  "General Trade"},
        {"OUT-007", "Kios Maju Bersama",    "Dedi Kurniawan","R04-Timur",   "Tebing Tinggi","Retail",  "General Trade"},
        {"OUT-008", "Grosir Nusantara",     "Dedi Kurniawan","R04-Timur",   "Tebing Tinggi","Grosir",  "Wholesale"},
        {"OUT-009", "Toko Pelita Indah",    "Andi Pratama",  "R01-Utara",   "Medan",        "Retail",  "General Trade"},
        {"OUT-010", "Warung Sejahtera",     "Budi Santoso",  "R02-Selatan", "Deli Serdang", "Retail",  "General Trade"}
    };

    for (const auto& s : seedOutlets) {
        OutletMasterRecord o;
        o.fileId = "demo_dmp";
        o.outletNo = s.no;
        o.name = s.name;
        o.outletKey = fmt::makeOutletKey(s.no, s.name);
        o.salesman = s.salesman;
        o.salesTeam = "Tim M245";
        o.rayon = s.rayon;
        o.kabupaten = s.kab;
        o.kecamatan = "Kec. Utama";
        o.tipe = s.tipe;
        o.channel = s.channel;
        o.kreditLimit = 25000000.0;
        outOutlets.push_back(std::move(o));
    }

    struct SeedSku {
        const char* pcode;
        const char* product;
        const char* subbrand;
        const char* divisi;
        const char* kemasan;
        int isi;
        double pricePerPcs;
    };
    const std::vector<SeedSku> skus = {
        {"SKU-101", "Biskuit Krim Coklat 120g",  "Krimo",    "Div 5",  "CAR/24", 24, 6500.0},
        {"SKU-102", "Wafer Vanila Family 200g",  "Krimo",    "Div 5",  "CAR/20", 20, 9200.0},
        {"SKU-201", "Kopi Tubruk Classic 150g",  "Aroma",    "Div 6",  "CAR/40", 40, 8800.0},
        {"SKU-202", "Teh Melati Celup 25s",      "Aroma",    "Div 6",  "CAR/36", 36, 5900.0},
        {"SKU-301", "Minuman Isotonik 350ml",    "SegarPro", "Div 8",  "CAR/24", 24, 4800.0},
        {"SKU-401", "Sereal Oat Madu 300g",      "NutriGo",  "Div 16", "CAR/12", 12, 18500.0}
    };

    const std::vector<std::string> months = {"2026-09", "2026-10", "2026-11", "2026-12"};
    int invCounter = 1001;

    for (size_t mIdx = 0; mIdx < months.size(); ++mIdx) {
        const std::string& period = months[mIdx];
        for (int w = 0; w < 4; ++w) {
            int dayNum = 3 + w * 7;
            char dayBuf[16];
            std::snprintf(dayBuf, sizeof(dayBuf), "%s-%02d", period.c_str(), dayNum);
            char wkBuf[16];
            std::snprintf(wkBuf, sizeof(wkBuf), "W%02d", static_cast<int>(mIdx * 4 + w + 36));

            for (size_t oIdx = 0; oIdx < seedOutlets.size(); ++oIdx) {
                // Leave last 2 outlets inactive in the latest month so "Belum Transaksi" is demonstrable
                if (mIdx == months.size() - 1 && oIdx >= 8) continue;

                const auto& o = seedOutlets[oIdx];
                char invBuf[24];
                std::snprintf(invBuf, sizeof(invBuf), "INV-%05d", invCounter++);

                for (size_t k = 0; k < 2; ++k) {
                    const auto& sku = skus[(oIdx + w + k) % skus.size()];
                    int cartons = 3 + static_cast<int>((oIdx * 2 + w + mIdx) % 7);
                    int pcs = cartons * sku.isi;
                    double amt = pcs * sku.pricePerPcs;

                    TransactionRecord tx;
                    tx.fileId = "demo_lbp";
                    tx.day = dayBuf;
                    tx.periode = period;
                    tx.week = wkBuf;
                    tx.invoice = invBuf;
                    tx.tt = "F";
                    tx.salesman = o.salesman;
                    tx.salesTeam = "Tim M245";
                    tx.rayon = o.rayon;
                    tx.outletNo = o.no;
                    tx.outletName = o.name;
                    tx.outletKey = fmt::makeOutletKey(o.no, o.name);
                    tx.tipe = o.tipe;
                    tx.pcode = sku.pcode;
                    tx.product = sku.product;
                    tx.kemasan = sku.kemasan;
                    tx.isiPerCarton = sku.isi;
                    tx.subbrand = sku.subbrand;
                    tx.divisi = sku.divisi;
                    tx.qtyPcs = static_cast<double>(pcs);
                    tx.qtyCarton = static_cast<double>(cartons);
                    tx.amount = amt;
                    tx.total = amt;
                    tx.channel = o.channel;
                    tx.kabupaten = o.kab;
                    tx.kecamatan = "Kec. Utama";
                    outTransactions.push_back(std::move(tx));
                }

                // Add a small return entry on some invoices to verify F - R return math
                if (w == 2 && oIdx == 1) {
                    const auto& sku = skus[0];
                    TransactionRecord ret;
                    ret.fileId = "demo_lbp";
                    ret.day = dayBuf;
                    ret.periode = period;
                    ret.week = wkBuf;
                    ret.invoice = std::string("RET-") + std::to_string(invCounter);
                    ret.tt = "R";
                    ret.salesman = o.salesman;
                    ret.salesTeam = "Tim M245";
                    ret.rayon = o.rayon;
                    ret.outletNo = o.no;
                    ret.outletName = o.name;
                    ret.outletKey = fmt::makeOutletKey(o.no, o.name);
                    ret.tipe = o.tipe;
                    ret.pcode = sku.pcode;
                    ret.product = sku.product;
                    ret.kemasan = sku.kemasan;
                    ret.isiPerCarton = sku.isi;
                    ret.subbrand = sku.subbrand;
                    ret.divisi = sku.divisi;
                    ret.qtyPcs = static_cast<double>(sku.isi);
                    ret.qtyCarton = 1.0;
                    ret.amount = sku.isi * sku.pricePerPcs;
                    ret.total = ret.amount;
                    ret.channel = o.channel;
                    ret.kabupaten = o.kab;
                    ret.kecamatan = "Kec. Utama";
                    outTransactions.push_back(std::move(ret));
                }
            }
        }
    }
}

} // namespace m245
