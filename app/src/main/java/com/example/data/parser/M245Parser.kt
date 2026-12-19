package com.example.data.parser

import com.example.data.local.OutletMasterEntity
import com.example.data.local.TransactionEntity
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import org.json.JSONObject

data class ParseError(
    val fileName: String,
    val line: Int,
    val reason: String,
    val raw: String
)

data class StreamingParseSummary(
    val fileType: String,
    val rowCount: Int,
    val months: List<String>,
    val errors: List<ParseError>,
    val totalErrorCount: Int,
    val duplicateCount: Int = 0
)

sealed interface ParsedFilePayload {
    data class LbpPayload(
        val rows: List<TransactionEntity>,
        val months: List<String>,
        val errors: List<ParseError>
    ) : ParsedFilePayload

    data class DmpPayload(
        val outlets: List<OutletMasterEntity>,
        val errors: List<ParseError>
    ) : ParsedFilePayload

    data class DbSnapshotPayload(
        val rows: List<TransactionEntity>,
        val outlets: List<OutletMasterEntity>,
        val months: List<String>,
        val errors: List<ParseError>
    ) : ParsedFilePayload
}

object M245Parser {

    private val LBP_ALIASES: Map<String, List<String>> = mapOf(
        "date" to listOf("tanggal faktur", "tanggal", "tgl faktur", "tgl", "date"),
        "invoice" to listOf("faktur", "no faktur", "nomor faktur", "invoice"),
        "transtype" to listOf("transtype", "trans type", "tipe transaksi"),
        "salesman" to listOf("salesman", "nama salesman", "sales"),
        "salesteam" to listOf("sales team", "team", "tim sales"),
        "rayon" to listOf("rayon", "nama rayon", "namarayon", "kode rayon", "koderayon", "wilayah", "area", "area sales", "region", "distrik", "cluster", "zona", "sub area", "subrayon"),
        "outletno" to listOf("no outlet", "kode outlet", "kode pelanggan", "kodeoutlet"),
        "outlet" to listOf("nama outlet", "outlet", "nama toko", "customer", "namaoutlet"),
        "tipe" to listOf("tipe outlet", "tipe", "type outlet", "namaclass", "class", "outlet class", "kodeclass"),
        "pcode" to listOf("pcode", "kode produk", "sku"),
        "product" to listOf("nama produk", "produk", "product"),
        "kemasan" to listOf("kemasan", "packaging", "isi per karton"),
        "subbrandname" to listOf(
            "subbrandname", "subrandname", "sub brand name", "sub rand name",
            "nama subbrand", "nama subrand", "namasubbrand", "namasubrand",
            "subbrand nama", "subrand nama", "subbrand", "subrand"
        ),
        "divisi" to listOf("divisi", "division", "kategori"),
        "qty" to listOf("qtypcs", "qty", "quantity", "jumlah", "pcs"),
        "amount" to listOf("amount", "gross", "nilai bruto", "harga bruto"),
        "disc" to listOf("disc", "diskon"),
        "disc1kh" to listOf("disc1kh", "disc 1kh"),
        "proamount" to listOf("proamount", "promo amount", "promo"),
        "total" to listOf("total", "net", "net sales"),
        "channel" to listOf("channel", "kanal"),
        "kabupaten" to listOf("kabupaten", "kab", "kota"),
        "kecamatan" to listOf("kecamatan", "kec"),
        "kelurahan" to listOf("kelurahan", "desa"),
        "week" to listOf("week", "minggu"),
        "periode" to listOf("periode", "period", "prd", "per", "periode penjualan", "periode faktur", "fiscal period")
    )

    private val DMP_ALIASES: Map<String, List<String>> = mapOf(
        "outletno" to listOf("no outlet", "kode outlet", "kode pelanggan", "kodeoutlet"),
        "outlet" to listOf("nama outlet", "outlet", "nama toko", "customer", "namaoutlet"),
        "alamat" to listOf("alamat", "address"),
        "rayon" to listOf("rayon", "nama rayon", "namarayon", "kode rayon", "koderayon", "wilayah", "area", "area sales", "region", "distrik", "cluster", "zona", "sub area", "subrayon"),
        "kabupaten" to listOf("kabupaten", "kab", "kota"),
        "kecamatan" to listOf("kecamatan", "kec"),
        "kelurahan" to listOf("kelurahan", "desa"),
        "tipe" to listOf("namaclass", "kodeclass", "tipe outlet", "tipe", "type outlet", "class", "outlet class"),
        "grup" to listOf("grup outlet", "grup", "namakodegroupoutlet"),
        "channel" to listOf("channel", "kanal", "namachannel"),
        "salesman" to listOf("salesman", "sales", "nama sales"),
        "salesteam" to listOf("sales team", "team sales", "namateam"),
        "kreditlimit" to listOf("kredit limit", "credit limit", "limitkredit")
    )

    private val nonAlphaNumRegex = Regex("[^a-z0-9]")
    private val headerScanRegex = Regex("faktur|tanggal|outlet|produk|salesman|qty|pelanggan", RegexOption.IGNORE_CASE)
    private val dmpHeaderRegex = Regex("outlet|pelanggan|customer|toko|no outlet|kodeoutlet", RegexOption.IGNORE_CASE)

    private fun normKey(s: String): String =
        s.lowercase(Locale.ROOT).replace(nonAlphaNumRegex, "")

    private fun detectDelim(line: String): Char {
        val candidates = charArrayOf('|', ';', '\t', ',')
        var best = '|'
        var bestCount = -1
        for (c in candidates) {
            val count = line.count { it == c }
            if (count > bestCount) {
                bestCount = count
                best = c
            }
        }
        return if (bestCount > 0) best else '|'
    }

    private fun splitLine(line: String, delim: Char): List<String> {
        val out = ArrayList<String>(28)
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    cur.append(c)
                }
            } else {
                when (c) {
                    '"' -> inQuotes = true
                    delim -> {
                        out.add(cur.toString())
                        cur.setLength(0)
                    }
                    else -> cur.append(c)
                }
            }
            i++
        }
        out.add(cur.toString())
        return out
    }

    fun toNum(raw: String?): Double = M245ValueParser.toNum(raw)

    fun parseIsoDate(raw: String?): String? = M245ValueParser.parseIsoDate(raw)

    private fun parseCartonFactor(kemasan: String): Double = M245ValueParser.parseCartonFactor(kemasan)

    private fun findHeaderLine(lines: List<String>, regex: Regex): Int {
        val limit = minOf(lines.size, 20)
        for (i in 0 until limit) {
            if (regex.containsMatchIn(lines[i])) return i
        }
        return -1
    }

    fun detectFileType(text: String): String {
        val lines = text.removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .split('\n')
            .filter { it.isNotBlank() }
        if (lines.isEmpty()) return "LBP"
        val hi = findHeaderLine(lines, headerScanRegex)
        val header = (if (hi >= 0) lines[hi] else lines[0]).lowercase(Locale.ROOT)
        if (header.contains("namaclass") || header.contains("kodeoutlet") || header.contains("kode outlet")) {
            val hasFakturCol = Regex("faktur|invoice").containsMatchIn(header)
            val hasTanggalCol = Regex("tanggal|tgl\\b|date").containsMatchIn(header)
            if (!hasFakturCol || !hasTanggalCol) return "DMP"
        }
        val hasFaktur = Regex("faktur|invoice").containsMatchIn(header)
        val hasTgl = Regex("tanggal|tgl\\b|date").containsMatchIn(header)
        val hasOutlet = Regex("outlet|pelanggan|customer|toko").containsMatchIn(header)
        val hasTt = Regex("transtype|trans type|tipe transaksi").containsMatchIn(header)

        if (hasFaktur && hasTgl) return "LBP"
        if (hasOutlet && !hasFaktur && !hasTt) return "DMP"
        return "LBP"
    }

    fun parseAnyFile(fileName: String, text: String): ParsedFilePayload {
        if (fileName.lowercase(Locale.ROOT).endsWith(".db")) {
            return parseDbSnapshot(fileName, text)
        }
        return when (detectFileType(text)) {
            "DMP" -> parseDmp(fileName, text)
            else -> parseLbp(fileName, text)
        }
    }

    fun parseLbp(fileName: String, text: String): ParsedFilePayload.LbpPayload {
        val lines = text.removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .split('\n')
            .filter { it.isNotBlank() }
        require(lines.isNotEmpty()) { "File LBP kosong." }

        val hi = findHeaderLine(lines, headerScanRegex)
        require(hi >= 0) { "Header LBP tidak ditemukan pada 20 baris pertama." }

        val delim = detectDelim(lines[hi])
        val header = splitLine(lines[hi], delim).map { it.trim() }
        val nh = header.map(::normKey)

        val idx = HashMap<String, Int>()
        for ((key, aliases) in LBP_ALIASES) {
            var found = -1
            for (alias in aliases) {
                val j = nh.indexOf(normKey(alias))
                if (j >= 0) {
                    found = j
                    break
                }
            }
            idx[key] = found
        }

        require((idx["date"] ?: -1) >= 0) { "Kolom Tanggal tidak ditemukan." }
        require((idx["amount"] ?: -1) >= 0 || (idx["total"] ?: -1) >= 0) {
            "Kolom AMOUNT / Total tidak ditemukan."
        }

        val records = ArrayList<TransactionEntity>(maxOf(16, lines.size - hi - 1))
        val errors = ArrayList<ParseError>()
        val months = LinkedHashSet<String>()

        for (i in (hi + 1) until lines.size) {
            val raw = lines[i]
            if (raw.isBlank()) continue
            val cells = splitLine(raw, delim)
            fun cell(key: String): String {
                val col = idx[key] ?: -1
                return if (col in cells.indices) cells[col].trim() else ""
            }

            val dayIso = parseIsoDate(cell("date"))
            if (dayIso == null) {
                errors.add(ParseError(fileName, i + 1, "Tanggal tidak valid", raw.take(120)))
                continue
            }

            val isRet = M245ValueParser.isReturnType(cell("transtype"))

            val amountRaw = toNum(cell("amount"))
            val totalRaw = toNum(cell("total"))
            val disc = toNum(cell("disc")).takeIf { it.isFinite() } ?: 0.0
            val disc1 = toNum(cell("disc1kh")).takeIf { it.isFinite() } ?: 0.0
            val pro = toNum(cell("proamount")).takeIf { it.isFinite() } ?: 0.0

            val amount = when {
                amountRaw.isFinite() -> abs(amountRaw)
                totalRaw.isFinite() -> abs(totalRaw)
                else -> Double.NaN
            }
            val total = when {
                totalRaw.isFinite() -> abs(totalRaw)
                amount.isFinite() -> abs(amount - disc - disc1 - pro)
                else -> Double.NaN
            }

            if (!amount.isFinite() && !total.isFinite()) {
                errors.add(ParseError(fileName, i + 1, "Nilai amount/total tidak valid", raw.take(120)))
                continue
            }

            val qty = abs(toNum(cell("qty")).takeIf { it.isFinite() } ?: 0.0)
            val kemasan = cell("kemasan")
            val cartonFactor = parseCartonFactor(kemasan)
            val qtyCarton = if (cartonFactor.isFinite() && cartonFactor > 0.0) qty / cartonFactor else 0.0

            val outletNo = cell("outletno")
            val outletName = cell("outlet").ifBlank { "(tanpa nama)" }
            val product = cell("product").ifBlank { "(tanpa nama)" }
            val pcode = cell("pcode").ifBlank { product }
            val periodeRaw = cell("periode")
            val periode = com.example.domain.M245Formatters.normalizeFiscalPeriod(periodeRaw)
            val weekRaw = cell("week")
            val week = M245ValueParser.normalizeWeekColumn(weekRaw)

            if (periode.isNotEmpty()) months.add(periode)

            records.add(
                TransactionEntity(
                    fileName = fileName,
                    day = dayIso,
                    periode = periode,
                    week = week,
                    invoice = cell("invoice").ifBlank { "-" },
                    tt = if (isRet) "R" else "F",
                    salesman = cell("salesman").ifBlank { "—" },
                    salesTeam = cell("salesteam").ifBlank { "—" },
                    rayon = cell("rayon").replace(Regex("\\s+"), " ").trim().ifBlank { "—" },
                    outletNo = outletNo,
                    outlet = outletName,
                    outletKey = "$outletNo|$outletName",
                    tipe = cell("tipe").ifBlank { "—" },
                    pcode = pcode,
                    product = product,
                    kemasan = kemasan,
                    cartonFactor = if (cartonFactor.isFinite()) cartonFactor else 0.0,
                    subbrand = cell("subbrandname").ifBlank { "—" },
                    divisi = cell("divisi").ifBlank { "—" },
                    qty = qty,
                    netQty = if (isRet) -qty else qty,
                    qtyCarton = qtyCarton,
                    netCarton = if (isRet) -qtyCarton else qtyCarton,
                    amount = if (amount.isFinite()) amount else 0.0,
                    disc = disc,
                    disc1kh = disc1,
                    pro = pro,
                    total = if (isRet) -(if (total.isFinite()) total else amount) else (if (total.isFinite()) total else amount),
                    channel = cell("channel").ifBlank { "—" },
                    kabupaten = cell("kabupaten").ifBlank { "—" },
                    kecamatan = cell("kecamatan").ifBlank { "—" },
                    kelurahan = cell("kelurahan").ifBlank { "—" }
                )
            )
        }

        require(records.isNotEmpty()) { "LBP: tidak ditemukan baris transaksi yang valid." }
        return ParsedFilePayload.LbpPayload(
            rows = records,
            months = months.sorted(),
            errors = errors
        )
    }

    fun parseDmp(fileName: String, text: String): ParsedFilePayload.DmpPayload {
        val lines = text.removePrefix("\uFEFF")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .split('\n')
            .filter { it.isNotBlank() }
        require(lines.isNotEmpty()) { "File DMP kosong." }

        val hi = findHeaderLine(lines, dmpHeaderRegex)
        require(hi >= 0) { "Header DMP tidak ditemukan." }

        val delim = detectDelim(lines[hi])
        val header = splitLine(lines[hi], delim).map { it.trim() }
        val nh = header.map(::normKey)

        val idx = HashMap<String, Int>()
        for ((key, aliases) in DMP_ALIASES) {
            var found = -1
            for (alias in aliases) {
                val j = nh.indexOf(normKey(alias))
                if (j >= 0) {
                    found = j
                    break
                }
            }
            idx[key] = found
        }

        require((idx["outletno"] ?: -1) >= 0 || (idx["outlet"] ?: -1) >= 0) {
            "File DMP membutuhkan kolom No Outlet atau Nama Outlet."
        }

        val outletsMap = LinkedHashMap<String, OutletMasterEntity>()
        val errors = ArrayList<ParseError>()

        for (i in (hi + 1) until lines.size) {
            val raw = lines[i]
            if (raw.isBlank()) continue
            val cells = splitLine(raw, delim)
            fun cell(key: String): String {
                val col = idx[key] ?: -1
                return if (col in cells.indices) cells[col].trim() else ""
            }

            val no = cell("outletno")
            val nm = cell("outlet")
            val key = no.ifBlank { nm }
            if (key.isBlank()) continue

            val kredit = toNum(cell("kreditlimit")).takeIf { it.isFinite() } ?: 0.0
            outletsMap[key] = OutletMasterEntity(
                outletKey = key,
                fileName = fileName,
                outletNo = no,
                outlet = nm.ifBlank { no },
                rayon = cell("rayon").replace(Regex("\\s+"), " ").trim().ifBlank { "—" },
                kabupaten = cell("kabupaten").ifBlank { "—" },
                kecamatan = cell("kecamatan").ifBlank { "—" },
                kelurahan = cell("kelurahan").ifBlank { "—" },
                tipe = cell("tipe").ifBlank { "—" },
                grup = cell("grup").ifBlank { "—" },
                channel = cell("channel").ifBlank { "—" },
                salesman = cell("salesman").ifBlank { "—" },
                salesTeam = cell("salesteam").ifBlank { "—" },
                kreditLimit = kredit
            )
        }

        require(outletsMap.isNotEmpty()) { "DMP: tidak ada baris outlet yang valid." }
        return ParsedFilePayload.DmpPayload(
            outlets = outletsMap.values.toList(),
            errors = errors
        )
    }

    private fun parseDbSnapshot(fileName: String, text: String): ParsedFilePayload.DbSnapshotPayload {
        val json = JSONObject(text)
        val rowsArr = json.optJSONArray("rows")
            ?: throw IllegalArgumentException("Format file .db tidak valid (rows tidak ditemukan).")

        val rows = ArrayList<TransactionEntity>(rowsArr.length())
        val months = LinkedHashSet<String>()
        for (i in 0 until rowsArr.length()) {
            val o = rowsArr.optJSONObject(i) ?: continue
            val day = o.optString("day", "")
            if (day.isBlank()) continue
            val periode = com.example.domain.M245Formatters.normalizeFiscalPeriod(o.optString("periode", ""))
            if (periode.isNotEmpty()) months.add(periode)
            val outletNo = o.optString("outletNo", "")
            val outletName = o.optString("outlet", "(tanpa nama)")
            rows.add(
                TransactionEntity(
                    fileName = fileName,
                    day = day,
                    periode = periode,
                    week = M245ValueParser.normalizeWeekColumn(o.optString("week", "")),
                    invoice = o.optString("invoice", "-"),
                    tt = o.optString("tt", "F"),
                    salesman = o.optString("salesman", "—"),
                    salesTeam = o.optString("salesTeam", "—"),
                    rayon = o.optString("rayon", "—"),
                    outletNo = outletNo,
                    outlet = outletName,
                    outletKey = o.optString("outletKey", "$outletNo|$outletName"),
                    tipe = o.optString("tipe", "—"),
                    pcode = o.optString("pcode", ""),
                    product = o.optString("product", "(tanpa nama)"),
                    kemasan = o.optString("kemasan", ""),
                    cartonFactor = o.optDouble("cartonFactor", 0.0).let { if (it.isFinite()) it else 0.0 },
                    subbrand = o.optString("subbrand", "—"),
                    divisi = o.optString("divisi", "—"),
                    qty = o.optDouble("qty", 0.0).let { if (it.isFinite()) it else 0.0 },
                    netQty = o.optDouble("netQty", 0.0).let { if (it.isFinite()) it else 0.0 },
                    qtyCarton = o.optDouble("qtyCarton", 0.0).let { if (it.isFinite()) it else 0.0 },
                    netCarton = o.optDouble("netCarton", 0.0).let { if (it.isFinite()) it else 0.0 },
                    amount = o.optDouble("amount", 0.0).let { if (it.isFinite()) it else 0.0 },
                    disc = o.optDouble("disc", 0.0).let { if (it.isFinite()) it else 0.0 },
                    disc1kh = o.optDouble("disc1kh", 0.0).let { if (it.isFinite()) it else 0.0 },
                    pro = o.optDouble("pro", 0.0).let { if (it.isFinite()) it else 0.0 },
                    total = o.optDouble("total", 0.0).let { if (it.isFinite()) it else 0.0 },
                    channel = o.optString("channel", "—"),
                    kabupaten = o.optString("kabupaten", "—"),
                    kecamatan = o.optString("kecamatan", "—"),
                    kelurahan = o.optString("kelurahan", "—")
                )
            )
        }

        val outlets = ArrayList<OutletMasterEntity>()
        val masterArr = json.optJSONArray("outletMaster")
        if (masterArr != null) {
            for (i in 0 until masterArr.length()) {
                val entry = masterArr.optJSONArray(i)
                val obj = entry?.optJSONObject(1) ?: masterArr.optJSONObject(i) ?: continue
                val no = obj.optString("outletNo", "")
                val nm = obj.optString("outlet", "")
                val key = no.ifBlank { nm }
                if (key.isBlank()) continue
                outlets.add(
                    OutletMasterEntity(
                        outletKey = key,
                        fileName = fileName,
                        outletNo = no,
                        outlet = nm.ifBlank { no },
                        rayon = obj.optString("rayon", "—"),
                        kabupaten = obj.optString("kabupaten", "—"),
                        kecamatan = obj.optString("kecamatan", "—"),
                        kelurahan = obj.optString("kelurahan", "—"),
                        tipe = obj.optString("tipe", "—"),
                        grup = obj.optString("grup", "—"),
                        channel = obj.optString("channel", "—"),
                        salesman = obj.optString("salesman", "—"),
                        salesTeam = obj.optString("salesTeam", "—"),
                        kreditLimit = obj.optDouble("kreditlimit", 0.0).let { if (it.isFinite()) it else 0.0 }
                    )
                )
            }
        }

        return ParsedFilePayload.DbSnapshotPayload(
            rows = rows,
            outlets = outlets,
            months = months.sorted(),
            errors = emptyList()
        )
    }


    /**
     * Memory-bounded streaming parser for large CSV/TSV/TXT LBP & DMP files (100MB - 500MB+).
     * Probes only the first 25 non-blank lines to detect file type and column indices, then
     * streams line-by-line with a 64KB buffer, interns repetitive strings, and flushes fixed-size
     * batches directly to SQLite so peak JVM RAM stays flat (< 25 MB).
     */
    suspend fun streamParseCsvFile(
        fileName: String,
        openStream: () -> InputStream?,
        batchSize: Int = 2_500,
        existingDedupKeys: MutableSet<String>? = null,
        isCancelled: () -> Boolean = { false },
        onPrepareFileType: suspend (fileType: String) -> Unit,
        onLbpBatch: suspend (List<TransactionEntity>) -> Unit,
        onDmpBatch: suspend (List<OutletMasterEntity>) -> Unit,
        onProgress: (rowsImported: Int) -> Unit = {},
        onProgressStats: (rowsImported: Int, duplicatesSkipped: Int) -> Unit = { r, _ -> onProgress(r) }
    ): StreamingParseSummary {
        // Pass 1: Read only first 25 non-blank lines to detect file type & header (< 10 KB RAM)
        val previewLines = ArrayList<String>(25)
        val probeStream = openStream() ?: throw IllegalArgumentException("Gagal membuka file $fileName")
        probeStream.use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8), 16_384).use { reader ->
                var first = true
                while (previewLines.size < 25) {
                    val raw = reader.readLine() ?: break
                    val clean = if (first) raw.removePrefix("\uFEFF") else raw
                    first = false
                    if (clean.isNotBlank()) previewLines.add(clean)
                }
            }
        }
        require(previewLines.isNotEmpty()) { "File $fileName kosong." }

        val detectedType = detectFileType(previewLines.joinToString("\n"))
        onPrepareFileType(detectedType)

        // Compact string interner capped to prevent unbounded growth on unique invoice numbers
        val stringPool = HashMap<String, String>(4096)
        fun intern(value: String): String {
            if (value.isEmpty()) return ""
            val existing = stringPool[value]
            if (existing != null) return existing
            if (stringPool.size < 16_000) {
                stringPool[value] = value
            }
            return value
        }

        val errors = ArrayList<ParseError>(64)
        var totalErrorCount = 0
        var duplicateCount = 0
        val months = LinkedHashSet<String>()
        var totalValidRows = 0
        val internedFileName = intern(fileName)
        val whitespaceRegex = Regex("\\s+")

        if (detectedType == "DMP") {
            val headerIdx = findHeaderLine(previewLines, dmpHeaderRegex)
            require(headerIdx >= 0) { "Header DMP tidak ditemukan." }
            val delim = detectDelim(previewLines[headerIdx])
            val header = splitLine(previewLines[headerIdx], delim).map { it.trim() }
            val nh = header.map(::normKey)

            val idx = HashMap<String, Int>()
            for ((key, aliases) in DMP_ALIASES) {
                var found = -1
                for (alias in aliases) {
                    val j = nh.indexOf(normKey(alias))
                    if (j >= 0) {
                        found = j
                        break
                    }
                }
                idx[key] = found
            }
            require((idx["outletno"] ?: -1) >= 0 || (idx["outlet"] ?: -1) >= 0) {
                "File DMP membutuhkan kolom No Outlet atau Nama Outlet."
            }

            val outletsMap = LinkedHashMap<String, OutletMasterEntity>()
            val dataStream = openStream() ?: throw IllegalArgumentException("Gagal membuka file $fileName")
            dataStream.use { stream ->
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8), 65_536).use { reader ->
                    var nonBlankSeen = 0
                    var first = true
                    while (true) {
                        if (nonBlankSeen % 512 == 0 && isCancelled()) {
                            throw CancellationException("Impor dibatalkan oleh pengguna.")
                        }
                        val rawLine = reader.readLine() ?: break
                        val clean = if (first) rawLine.removePrefix("\uFEFF") else rawLine
                        first = false
                        if (clean.isBlank()) continue
                        if (nonBlankSeen <= headerIdx) {
                            nonBlankSeen++
                            continue
                        }
                        nonBlankSeen++

                        val cells = splitLine(clean, delim)
                        fun cell(key: String): String {
                            val col = idx[key] ?: -1
                            return if (col in cells.indices) cells[col].trim() else ""
                        }

                        val no = cell("outletno")
                        val nm = cell("outlet")
                        val key = no.ifBlank { nm }
                        if (key.isBlank()) continue

                        val kredit = toNum(cell("kreditlimit")).takeIf { it.isFinite() } ?: 0.0
                        outletsMap[key] = OutletMasterEntity(
                            outletKey = key,
                            fileName = internedFileName,
                            outletNo = no,
                            outlet = nm.ifBlank { no },
                            rayon = intern(cell("rayon").replace(whitespaceRegex, " ").trim().ifBlank { "—" }),
                            kabupaten = intern(cell("kabupaten").ifBlank { "—" }),
                            kecamatan = intern(cell("kecamatan").ifBlank { "—" }),
                            kelurahan = intern(cell("kelurahan").ifBlank { "—" }),
                            tipe = intern(cell("tipe").ifBlank { "—" }),
                            grup = intern(cell("grup").ifBlank { "—" }),
                            channel = intern(cell("channel").ifBlank { "—" }),
                            salesman = intern(cell("salesman").ifBlank { "—" }),
                            salesTeam = intern(cell("salesteam").ifBlank { "—" }),
                            kreditLimit = kredit
                        )
                    }
                }
            }

            val allOutlets = outletsMap.values.toList()
            require(allOutlets.isNotEmpty()) { "DMP: tidak ditemukan baris master outlet yang valid." }
            var flushed = 0
            allOutlets.chunked(batchSize).forEach { chunk ->
                onDmpBatch(chunk)
                flushed += chunk.size
                onProgress(flushed)
            }
            return StreamingParseSummary(
                fileType = "DMP",
                rowCount = allOutlets.size,
                months = emptyList(),
                errors = errors,
                totalErrorCount = totalErrorCount
            )
        }

        // Streaming LBP Path
        val headerIdx = findHeaderLine(previewLines, headerScanRegex)
        require(headerIdx >= 0) { "Header LBP tidak ditemukan pada 25 baris pertama." }
        val delim = detectDelim(previewLines[headerIdx])
        val header = splitLine(previewLines[headerIdx], delim).map { it.trim() }
        val nh = header.map(::normKey)

        val idx = HashMap<String, Int>()
        for ((key, aliases) in LBP_ALIASES) {
            var found = -1
            for (alias in aliases) {
                val j = nh.indexOf(normKey(alias))
                if (j >= 0) {
                    found = j
                    break
                }
            }
            idx[key] = found
        }
        require((idx["date"] ?: -1) >= 0) { "Kolom Tanggal tidak ditemukan." }
        require((idx["amount"] ?: -1) >= 0 || (idx["total"] ?: -1) >= 0) {
            "Kolom AMOUNT / Total tidak ditemukan."
        }

        val batch = ArrayList<TransactionEntity>(batchSize)
        val dataStream = openStream() ?: throw IllegalArgumentException("Gagal membuka file $fileName")
        dataStream.use { stream ->
            BufferedReader(InputStreamReader(stream, Charsets.UTF_8), 65_536).use { reader ->
                var physicalLine = 0
                var nonBlankSeen = 0
                var first = true
                while (true) {
                    if (physicalLine % 512 == 0 && isCancelled()) {
                        throw CancellationException("Impor dibatalkan oleh pengguna.")
                    }
                    val rawLine = reader.readLine() ?: break
                    physicalLine++
                    val clean = if (first) rawLine.removePrefix("\uFEFF") else rawLine
                    first = false
                    if (clean.isBlank()) continue
                    if (nonBlankSeen <= headerIdx) {
                        nonBlankSeen++
                        continue
                    }
                    nonBlankSeen++

                    val cells = splitLine(clean, delim)
                    fun cell(key: String): String {
                        val col = idx[key] ?: -1
                        return if (col in cells.indices) cells[col].trim() else ""
                    }

                    val dayIso = parseIsoDate(cell("date"))
                    if (dayIso == null) {
                        totalErrorCount++
                        if (errors.size < 2_000) {
                            errors.add(ParseError(fileName, physicalLine, "Tanggal tidak valid", clean.take(120)))
                        }
                        continue
                    }

                    val isRet = M245ValueParser.isReturnType(cell("transtype"))

                    val amountRaw = toNum(cell("amount"))
                    val totalRaw = toNum(cell("total"))
                    val disc = toNum(cell("disc")).takeIf { it.isFinite() } ?: 0.0
                    val disc1 = toNum(cell("disc1kh")).takeIf { it.isFinite() } ?: 0.0
                    val pro = toNum(cell("proamount")).takeIf { it.isFinite() } ?: 0.0

                    val amount = when {
                        amountRaw.isFinite() -> abs(amountRaw)
                        totalRaw.isFinite() -> abs(totalRaw)
                        else -> Double.NaN
                    }
                    val total = when {
                        totalRaw.isFinite() -> abs(totalRaw)
                        amount.isFinite() -> abs(amount - disc - disc1 - pro)
                        else -> Double.NaN
                    }

                    if (!amount.isFinite() && !total.isFinite()) {
                        totalErrorCount++
                        if (errors.size < 2_000) {
                            errors.add(ParseError(fileName, physicalLine, "Nilai amount/total tidak valid", clean.take(120)))
                        }
                        continue
                    }

                    val qty = abs(toNum(cell("qty")).takeIf { it.isFinite() } ?: 0.0)
                    val kemasan = intern(cell("kemasan"))
                    val cartonFactor = parseCartonFactor(kemasan)
                    val qtyCarton = if (cartonFactor.isFinite() && cartonFactor > 0.0) qty / cartonFactor else 0.0

                    val outletNo = intern(cell("outletno"))
                    val outletName = intern(cell("outlet").ifBlank { "(tanpa nama)" })
                    val product = intern(cell("product").ifBlank { "(tanpa nama)" })
                    val pcode = intern(cell("pcode").ifBlank { product })
                    val periode = intern(
                        com.example.domain.M245Formatters.normalizeFiscalPeriod(cell("periode"))
                    )
                    val week = intern(M245ValueParser.normalizeWeekColumn(cell("week")))

                    val entity = TransactionEntity(
                        fileName = internedFileName,
                        day = intern(dayIso),
                        periode = periode,
                        week = week,
                        invoice = cell("invoice").ifBlank { "-" },
                        tt = if (isRet) "R" else "F",
                        salesman = intern(cell("salesman").ifBlank { "—" }),
                        salesTeam = intern(cell("salesteam").ifBlank { "—" }),
                        rayon = intern(cell("rayon").replace(whitespaceRegex, " ").trim().ifBlank { "—" }),
                        outletNo = outletNo,
                        outlet = outletName,
                        outletKey = intern("$outletNo|$outletName"),
                        tipe = intern(cell("tipe").ifBlank { "—" }),
                        pcode = pcode,
                        product = product,
                        kemasan = kemasan,
                        cartonFactor = if (cartonFactor.isFinite()) cartonFactor else 0.0,
                        subbrand = intern(cell("subbrandname").ifBlank { "—" }),
                        divisi = intern(cell("divisi").ifBlank { "—" }),
                        qty = qty,
                        netQty = if (isRet) -qty else qty,
                        qtyCarton = qtyCarton,
                        netCarton = if (isRet) -qtyCarton else qtyCarton,
                        amount = if (amount.isFinite()) amount else 0.0,
                        disc = disc,
                        disc1kh = disc1,
                        pro = pro,
                        total = if (isRet) -(if (total.isFinite()) total else amount) else (if (total.isFinite()) total else amount),
                        channel = intern(cell("channel").ifBlank { "—" }),
                        kabupaten = intern(cell("kabupaten").ifBlank { "—" }),
                        kecamatan = intern(cell("kecamatan").ifBlank { "—" }),
                        kelurahan = intern(cell("kelurahan").ifBlank { "—" })
                    )

                    if (existingDedupKeys != null) {
                        val sig = M245LargeDataEngine.transactionDedupKey(entity)
                        if (!existingDedupKeys.add(sig)) {
                            duplicateCount++
                            continue
                        }
                    }

                    if (periode.isNotEmpty()) months.add(periode)
                    batch.add(entity)
                    totalValidRows++

                    if (batch.size >= batchSize) {
                        if (isCancelled()) throw CancellationException("Impor dibatalkan oleh pengguna.")
                        onLbpBatch(batch)
                        batch.clear()
                        onProgressStats(totalValidRows, duplicateCount)
                    }
                }
            }
        }

        if (batch.isNotEmpty()) {
            if (isCancelled()) throw CancellationException("Impor dibatalkan oleh pengguna.")
            onLbpBatch(batch)
            batch.clear()
            onProgressStats(totalValidRows, duplicateCount)
        }

        require(totalValidRows > 0 || duplicateCount > 0) { "LBP: tidak ditemukan baris transaksi yang valid." }
        return StreamingParseSummary(
            fileType = "LBP",
            rowCount = totalValidRows,
            months = months.sorted(),
            errors = errors,
            totalErrorCount = totalErrorCount,
            duplicateCount = duplicateCount
        )
    }

    /**
     * True streaming Excel .xlsx ingestion for large LBP / DMP workbooks without loading
     * the entire workbook or building a giant intermediate text buffer in RAM.
     */
    suspend fun streamParseXlsxFile(
        fileName: String,
        xlsxFile: java.io.File,
        batchSize: Int = 2_500,
        existingDedupKeys: MutableSet<String>? = null,
        isCancelled: () -> Boolean = { false },
        onPrepareFileType: suspend (fileType: String) -> Unit,
        onLbpBatch: (List<TransactionEntity>) -> Unit,
        onDmpBatch: (List<OutletMasterEntity>) -> Unit,
        onProgressStats: (rowsImported: Int, duplicatesSkipped: Int) -> Unit = { _, _ -> }
    ): StreamingParseSummary {
        val previewRows = M245LargeDataEngine.peekXlsxRows(xlsxFile, maxRows = 25)
        require(previewRows.isNotEmpty()) { "File Excel $fileName kosong." }

        val previewLines = previewRows.map { row -> row.joinToString("|") }
        val detectedType = detectFileType(previewLines.joinToString("\n"))
        onPrepareFileType(detectedType)

        val stringPool = HashMap<String, String>(4096)
        fun intern(value: String): String {
            if (value.isEmpty()) return ""
            val existing = stringPool[value]
            if (existing != null) return existing
            if (stringPool.size < 16_000) stringPool[value] = value
            return value
        }

        val errors = ArrayList<ParseError>(64)
        var totalErrorCount = 0
        var duplicateCount = 0
        val months = LinkedHashSet<String>()
        var totalValidRows = 0
        val internedFileName = intern(fileName)
        val whitespaceRegex = Regex("\\s+")

        if (detectedType == "DMP") {
            val headerIdx = findHeaderLine(previewLines, dmpHeaderRegex)
            require(headerIdx >= 0) { "Header DMP tidak ditemukan di file Excel." }
            val nh = previewRows[headerIdx].map { normKey(it.trim()) }
            val idx = HashMap<String, Int>()
            for ((key, aliases) in DMP_ALIASES) {
                var found = -1
                for (alias in aliases) {
                    val j = nh.indexOf(normKey(alias))
                    if (j >= 0) {
                        found = j
                        break
                    }
                }
                idx[key] = found
            }
            require((idx["outletno"] ?: -1) >= 0 || (idx["outlet"] ?: -1) >= 0) {
                "File DMP Excel membutuhkan kolom No Outlet atau Nama Outlet."
            }

            val outletsMap = LinkedHashMap<String, OutletMasterEntity>()
            var nonBlankSeen = 0
            M245LargeDataEngine.streamXlsxRows(xlsxFile = xlsxFile, isCancelled = isCancelled) { _, cells ->
                if (nonBlankSeen <= headerIdx) {
                    nonBlankSeen++
                    return@streamXlsxRows
                }
                nonBlankSeen++
                fun cell(key: String): String {
                    val col = idx[key] ?: -1
                    return if (col in cells.indices) cells[col].trim() else ""
                }
                val no = cell("outletno")
                val nm = cell("outlet")
                val key = no.ifBlank { nm }
                if (key.isBlank()) return@streamXlsxRows
                val kredit = toNum(cell("kreditlimit")).takeIf { it.isFinite() } ?: 0.0
                outletsMap[key] = OutletMasterEntity(
                    outletKey = key,
                    fileName = internedFileName,
                    outletNo = no,
                    outlet = nm.ifBlank { no },
                    rayon = intern(cell("rayon").replace(whitespaceRegex, " ").trim().ifBlank { "—" }),
                    kabupaten = intern(cell("kabupaten").ifBlank { "—" }),
                    kecamatan = intern(cell("kecamatan").ifBlank { "—" }),
                    kelurahan = intern(cell("kelurahan").ifBlank { "—" }),
                    tipe = intern(cell("tipe").ifBlank { "—" }),
                    grup = intern(cell("grup").ifBlank { "—" }),
                    channel = intern(cell("channel").ifBlank { "—" }),
                    salesman = intern(cell("salesman").ifBlank { "—" }),
                    salesTeam = intern(cell("salesteam").ifBlank { "—" }),
                    kreditLimit = kredit
                )
            }
            val allOutlets = outletsMap.values.toList()
            require(allOutlets.isNotEmpty()) { "DMP Excel: tidak ditemukan baris master outlet yang valid." }
            var flushed = 0
            allOutlets.chunked(batchSize).forEach { chunk ->
                if (isCancelled()) throw CancellationException("Impor dibatalkan oleh pengguna.")
                onDmpBatch(chunk)
                flushed += chunk.size
                onProgressStats(flushed, 0)
            }
            return StreamingParseSummary(
                fileType = "DMP",
                rowCount = allOutlets.size,
                months = emptyList(),
                errors = errors,
                totalErrorCount = totalErrorCount,
                duplicateCount = 0
            )
        }

        // Streaming LBP Excel path: flushes every [batchSize] rows directly to SQLite (O(1) RAM)
        val headerIdx = findHeaderLine(previewLines, headerScanRegex)
        require(headerIdx >= 0) { "Header LBP tidak ditemukan pada 25 baris pertama Excel." }
        val nh = previewRows[headerIdx].map { normKey(it.trim()) }
        val idx = HashMap<String, Int>()
        for ((key, aliases) in LBP_ALIASES) {
            var found = -1
            for (alias in aliases) {
                val j = nh.indexOf(normKey(alias))
                if (j >= 0) {
                    found = j
                    break
                }
            }
            idx[key] = found
        }
        require((idx["date"] ?: -1) >= 0) { "Kolom Tanggal tidak ditemukan di Excel." }
        require((idx["amount"] ?: -1) >= 0 || (idx["total"] ?: -1) >= 0) {
            "Kolom AMOUNT / Total tidak ditemukan di Excel."
        }

        val currentBatch = ArrayList<TransactionEntity>(batchSize)
        var nonBlankSeen = 0

        M245LargeDataEngine.streamXlsxRows(xlsxFile = xlsxFile, isCancelled = isCancelled) { rowNum, cells ->
            if (nonBlankSeen <= headerIdx) {
                nonBlankSeen++
                return@streamXlsxRows
            }
            nonBlankSeen++

            fun cell(key: String): String {
                val col = idx[key] ?: -1
                return if (col in cells.indices) cells[col].trim() else ""
            }

            val dayIso = parseIsoDate(cell("date"))
            if (dayIso == null) {
                totalErrorCount++
                if (errors.size < 2_000) {
                    errors.add(ParseError(fileName, rowNum, "Tanggal tidak valid", cells.joinToString(" | ").take(120)))
                }
                return@streamXlsxRows
            }

            val isRet = M245ValueParser.isReturnType(cell("transtype"))
            val amountRaw = toNum(cell("amount"))
            val totalRaw = toNum(cell("total"))
            val disc = toNum(cell("disc")).takeIf { it.isFinite() } ?: 0.0
            val disc1 = toNum(cell("disc1kh")).takeIf { it.isFinite() } ?: 0.0
            val pro = toNum(cell("proamount")).takeIf { it.isFinite() } ?: 0.0

            val amount = when {
                amountRaw.isFinite() -> abs(amountRaw)
                totalRaw.isFinite() -> abs(totalRaw)
                else -> Double.NaN
            }
            val total = when {
                totalRaw.isFinite() -> abs(totalRaw)
                amount.isFinite() -> abs(amount - disc - disc1 - pro)
                else -> Double.NaN
            }

            if (!amount.isFinite() && !total.isFinite()) {
                totalErrorCount++
                if (errors.size < 2_000) {
                    errors.add(ParseError(fileName, rowNum, "Nilai amount/total tidak valid", cells.joinToString(" | ").take(120)))
                }
                return@streamXlsxRows
            }

            val qty = abs(toNum(cell("qty")).takeIf { it.isFinite() } ?: 0.0)
            val kemasan = intern(cell("kemasan"))
            val cartonFactor = parseCartonFactor(kemasan)
            val qtyCarton = if (cartonFactor.isFinite() && cartonFactor > 0.0) qty / cartonFactor else 0.0

            val outletNo = intern(cell("outletno"))
            val outletName = intern(cell("outlet").ifBlank { "(tanpa nama)" })
            val product = intern(cell("product").ifBlank { "(tanpa nama)" })
            val pcode = intern(cell("pcode").ifBlank { product })
            val periode = intern(com.example.domain.M245Formatters.normalizeFiscalPeriod(cell("periode")))
            val week = intern(M245ValueParser.normalizeWeekColumn(cell("week")))

            val entity = TransactionEntity(
                fileName = internedFileName,
                day = intern(dayIso),
                periode = periode,
                week = week,
                invoice = cell("invoice").ifBlank { "-" },
                tt = if (isRet) "R" else "F",
                salesman = intern(cell("salesman").ifBlank { "—" }),
                salesTeam = intern(cell("salesteam").ifBlank { "—" }),
                rayon = intern(cell("rayon").replace(whitespaceRegex, " ").trim().ifBlank { "—" }),
                outletNo = outletNo,
                outlet = outletName,
                outletKey = intern("$outletNo|$outletName"),
                tipe = intern(cell("tipe").ifBlank { "—" }),
                pcode = pcode,
                product = product,
                kemasan = kemasan,
                cartonFactor = if (cartonFactor.isFinite()) cartonFactor else 0.0,
                subbrand = intern(cell("subbrandname").ifBlank { "—" }),
                divisi = intern(cell("divisi").ifBlank { "—" }),
                qty = qty,
                netQty = if (isRet) -qty else qty,
                qtyCarton = qtyCarton,
                netCarton = if (isRet) -qtyCarton else qtyCarton,
                amount = if (amount.isFinite()) amount else 0.0,
                disc = disc,
                disc1kh = disc1,
                pro = pro,
                total = if (isRet) -(if (total.isFinite()) total else amount) else (if (total.isFinite()) total else amount),
                channel = intern(cell("channel").ifBlank { "—" }),
                kabupaten = intern(cell("kabupaten").ifBlank { "—" }),
                kecamatan = intern(cell("kecamatan").ifBlank { "—" }),
                kelurahan = intern(cell("kelurahan").ifBlank { "—" })
            )

            if (existingDedupKeys != null) {
                val sig = M245LargeDataEngine.transactionDedupKey(entity)
                if (!existingDedupKeys.add(sig)) {
                    duplicateCount++
                    return@streamXlsxRows
                }
            }

            if (periode.isNotEmpty()) months.add(periode)
            currentBatch.add(entity)
            totalValidRows++

            if (currentBatch.size >= batchSize) {
                if (isCancelled()) throw CancellationException("Impor dibatalkan oleh pengguna.")
                onLbpBatch(currentBatch)
                currentBatch.clear()
                onProgressStats(totalValidRows, duplicateCount)
            }
        }

        if (currentBatch.isNotEmpty()) {
            if (isCancelled()) throw CancellationException("Impor dibatalkan oleh pengguna.")
            onLbpBatch(currentBatch)
            currentBatch.clear()
            onProgressStats(totalValidRows, duplicateCount)
        }

        require(totalValidRows > 0 || duplicateCount > 0) { "LBP Excel: tidak ditemukan baris transaksi yang valid." }
        return StreamingParseSummary(
            fileType = "LBP",
            rowCount = totalValidRows,
            months = months.sorted(),
            errors = errors,
            totalErrorCount = totalErrorCount,
            duplicateCount = duplicateCount
        )
    }
}
