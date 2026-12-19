package com.example.domain

import java.util.Locale

data class ShareClassificationResult(
    val detectedKind: ShareDetectedKind,
    val defaultTarget: ShareImportTarget,
    val previewSubtitle: String,
    val isSupported: Boolean = true,
    val errorReason: String? = null
)

/**
 * Mesin klasifikasi file masuk (Share Receiver / Open-With), konversi baris XLSX ke format
 * delimited aman, dan validasi pernyataan SQLite dump secara terisolasi (pure Kotlin / JVM-testable).
 */
object ShareReceiverEngine {

    private val SQLITE_MAGIC = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
    private val OLE2_XLS_MAGIC = byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11.toByte(), 0xE0.toByte())
    private val nonAlphaNum = Regex("[^a-z0-9]")

    private val sqlStartRegex = Regex(
        "^(?:--[^\\n]*\\n\\s*|/\\*[\\s\\S]*?\\*/\\s*)*(?:PRAGMA|BEGIN|CREATE\\s+TABLE|INSERT\\s+(?:OR\\s+\\w+\\s+)?INTO|REPLACE\\s+INTO|DROP\\s+TABLE)",
        setOf(RegexOption.IGNORE_CASE)
    )

    private val allowedSqlPrefixRegex = Regex(
        "^(?:CREATE\\s+(?:TEMP\\s+|TEMPORARY\\s+)?TABLE|CREATE\\s+(?:UNIQUE\\s+)?INDEX|INSERT\\s+(?:OR\\s+(?:REPLACE|IGNORE|ABORT|FAIL|ROLLBACK)\\s+)?INTO|REPLACE\\s+INTO)\\b",
        setOf(RegexOption.IGNORE_CASE)
    )

    private val blockedSqlTokenRegex = Regex(
        "\\b(?:ATTACH\\s+DATABASE|DETACH\\s+DATABASE|LOAD_EXTENSION|PRAGMA\\s+|VACUUM\\b|CREATE\\s+TRIGGER)\\b",
        setOf(RegexOption.IGNORE_CASE)
    )

    fun isSqliteMagic(bytes: ByteArray): Boolean {
        if (bytes.size < SQLITE_MAGIC.size) return false
        for (i in SQLITE_MAGIC.indices) {
            if (bytes[i] != SQLITE_MAGIC[i]) return false
        }
        return true
    }

    fun isZipMagic(bytes: ByteArray): Boolean {
        return bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte())
    }

    fun isLegacyOleXlsMagic(bytes: ByteArray): Boolean {
        if (bytes.size < OLE2_XLS_MAGIC.size) return false
        for (i in OLE2_XLS_MAGIC.indices) {
            if (bytes[i] != OLE2_XLS_MAGIC[i]) return false
        }
        return true
    }

    fun isImageMagic(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        val isJpeg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        val isPng = bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() && bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        val isWebp = bytes.size >= 12 &&
            bytes[0] == 0x52.toByte() && bytes[1] == 0x49.toByte() && bytes[2] == 0x46.toByte() && bytes[3] == 0x46.toByte() &&
            bytes[8] == 0x57.toByte() && bytes[9] == 0x45.toByte() && bytes[10] == 0x42.toByte() && bytes[11] == 0x50.toByte()
        return isJpeg || isPng || isWebp
    }

    /**
     * Mengklasifikasikan file berdasarkan ekstensi, MIME type, magic bytes, dan sampel teks / header kolom.
     */
    fun classifyFileSignature(
        displayName: String,
        mimeType: String?,
        headBytes: ByteArray,
        sampleText: String = "",
        tabularHeaders: List<String> = emptyList()
    ): ShareClassificationResult {
        val lowerName = displayName.lowercase(Locale.ROOT).trim()
        val ext = lowerName.substringAfterLast('.', "")
        val lowerMime = mimeType?.lowercase(Locale.ROOT).orEmpty()

        // 1. Foto / Gambar lapangan
        if (lowerMime.startsWith("image/") ||
            ext in setOf("jpg", "jpeg", "png", "webp", "heic", "heif") ||
            isImageMagic(headBytes)
        ) {
            return ShareClassificationResult(
                detectedKind = ShareDetectedKind.FIELD_PHOTO,
                defaultTarget = ShareImportTarget.FIELD_MEDIA,
                previewSubtitle = "Foto siap dilampirkan ke Aktivitas Harian atau Survei Kompetitor"
            )
        }

        // 2. Database SQLite biner (.db / .sqlite / .sqlite3 / .m245db)
        if (isSqliteMagic(headBytes)) {
            return ShareClassificationResult(
                detectedKind = ShareDetectedKind.DATABASE_SQLITE,
                defaultTarget = ShareImportTarget.DATABASE_BACKUP,
                previewSubtitle = "Database SQLite M245 · Pilih Gabung/Timpa & bagian data"
            )
        }

        // 3. Excel biner lama (.xls OLE2) -> pesan panduan jelas
        if (isLegacyOleXlsMagic(headBytes) || ext == "xls") {
            return ShareClassificationResult(
                detectedKind = ShareDetectedKind.UNSUPPORTED,
                defaultTarget = ShareImportTarget.UNSUPPORTED,
                previewSubtitle = "Format Excel lama (.xls) belum didukung langsung",
                isSupported = false,
                errorReason = "Simpan ulang sebagai Excel (.xlsx) atau CSV terlebih dahulu."
            )
        }

        // 4. Excel Modern (.xlsx)
        if (ext == "xlsx" || isZipMagic(headBytes) && (lowerMime.contains("spreadsheet") || lowerMime.contains("excel") || tabularHeaders.isNotEmpty())) {
            val tabularKind = classifyTabularHeaders(tabularHeaders)
            return buildTabularClassification(tabularKind, "Excel (.xlsx)")
        }

        val trimmedSample = sampleText.removePrefix("\uFEFF").trimStart()

        // 5. File SQL Dump (.sql atau konten SQL CREATE TABLE / INSERT INTO)
        if (ext == "sql" || lowerMime.contains("sql") || isSqlDumpContent(trimmedSample)) {
            val stmts = splitSqlStatements(trimmedSample)
            val allowedCount = stmts.count { isAllowedRestoreSqlStatement(it) }
            return if (allowedCount > 0 || ext == "sql") {
                ShareClassificationResult(
                    detectedKind = ShareDetectedKind.DATABASE_SQL_DUMP,
                    defaultTarget = ShareImportTarget.DATABASE_BACKUP,
                    previewSubtitle = "File Dump SQL · Akan dipindai aman di sandbox SQLite"
                )
            } else {
                ShareClassificationResult(
                    detectedKind = ShareDetectedKind.UNSUPPORTED,
                    defaultTarget = ShareImportTarget.UNSUPPORTED,
                    previewSubtitle = "File SQL tidak memuat pernyataan tabel/data yang valid",
                    isSupported = false,
                    errorReason = "Tidak ditemukan CREATE TABLE atau INSERT INTO pada file SQL."
                )
            }
        }

        // 6. File JSON (Template Studio KPI vs Backup DB JSON M245)
        if (ext == "json" || lowerMime.contains("json") || trimmedSample.startsWith("{") || trimmedSample.startsWith("[")) {
            return classifyJsonText(displayName, trimmedSample)
        }

        // 7. File ekstensi .db/.sqlite tapi bukan biner SQLite (mis. legacy JSON .db)
        if (ext in setOf("db", "sqlite", "sqlite3", "m245db")) {
            return ShareClassificationResult(
                detectedKind = ShareDetectedKind.DATABASE_JSON,
                defaultTarget = ShareImportTarget.DATABASE_BACKUP,
                previewSubtitle = "Snapshot Database M245 · Buka pratinjau untuk impor"
            )
        }

        // 8. CSV / TSV / TXT tabular
        if (ext in setOf("csv", "tsv", "txt") ||
            lowerMime.startsWith("text/") ||
            lowerMime.contains("csv")
        ) {
            val headers = tabularHeaders.ifEmpty { extractSampleDelimitedHeaders(trimmedSample) }
            val tabularKind = classifyTabularHeaders(headers)
            val formatLabel = when (ext) {
                "tsv" -> "TSV"
                "txt" -> "TXT"
                else -> "CSV"
            }
            return buildTabularClassification(tabularKind, formatLabel)
        }

        return ShareClassificationResult(
            detectedKind = ShareDetectedKind.UNSUPPORTED,
            defaultTarget = ShareImportTarget.UNSUPPORTED,
            previewSubtitle = "Ekstensi atau isi file tidak dikenali M245",
            isSupported = false,
            errorReason = "Format yang didukung: Excel (.xlsx), CSV, TXT, DB/SQLite, JSON, SQL, atau Foto."
        )
    }

    fun isSqlDumpContent(text: String): Boolean {
        val sample = text.removePrefix("\uFEFF").trimStart().take(4096)
        if (sample.isEmpty()) return false
        return sqlStartRegex.containsMatchIn(sample)
    }

    fun classifyJsonText(displayName: String, sampleText: String): ShareClassificationResult {
        val lower = sampleText.lowercase(Locale.ROOT)
        val isKpiTemplate = lower.contains("dynamic_kpi") ||
            lower.contains("primarymetric") ||
            lower.contains("outletqualifyrule") ||
            lower.contains("shortbadge") ||
            (lower.contains("\"rules\"") && lower.contains("\"metric\""))

        if (isKpiTemplate) {
            return ShareClassificationResult(
                detectedKind = ShareDetectedKind.DYNAMIC_KPI_TEMPLATE,
                defaultTarget = ShareImportTarget.DYNAMIC_KPI_TEMPLATE,
                previewSubtitle = "Template aturan Studio KPI Dinamis (.json) siap diimpor"
            )
        }

        val isM245DbJson = lower.contains("\"transactions\"") ||
            lower.contains("\"rows\"") ||
            lower.contains("\"outletmaster\"") ||
            lower.contains("\"settingconfigs\"") ||
            lower.contains("\"productmaster\"") ||
            lower.contains("\"dailyactivities\"") ||
            lower.contains("\"stockcards\"") ||
            lower.contains("\"appsettings\"")

        if (isM245DbJson) {
            return ShareClassificationResult(
                detectedKind = ShareDetectedKind.DATABASE_JSON,
                defaultTarget = ShareImportTarget.DATABASE_BACKUP,
                previewSubtitle = "Backup JSON M245 · Pilih Gabung/Timpa & kategori data"
            )
        }

        return ShareClassificationResult(
            detectedKind = ShareDetectedKind.UNSUPPORTED,
            defaultTarget = ShareImportTarget.UNSUPPORTED,
            previewSubtitle = "JSON '$displayName' bukan Backup DB maupun Template KPI M245",
            isSupported = false,
            errorReason = "Pastikan file JSON berasal dari ekspor Backup M245 atau Template Studio KPI."
        )
    }

    fun extractSampleDelimitedHeaders(sampleText: String): List<String> {
        val lines = sampleText.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(15)
            .toList()
        if (lines.isEmpty()) return emptyList()

        val headerHint = Regex("faktur|tanggal|outlet|produk|pcode|sku|salesman|qty|pelanggan|subbrand|kemasan", RegexOption.IGNORE_CASE)
        val headerLine = lines.firstOrNull { headerHint.containsMatchIn(it) } ?: lines.first()
        val delim = detectDelimiter(headerLine)
        return headerLine.split(delim).map { it.trim().trim('"') }.filter { it.isNotEmpty() }
    }

    fun classifyTabularHeaders(headers: List<String>): ShareDetectedKind {
        if (headers.isEmpty()) return ShareDetectedKind.LBP_SALES
        val norm = headers.map { it.lowercase(Locale.ROOT).replace(nonAlphaNum, "") }.toSet()

        val hasInvoice = norm.any { it.contains("faktur") || it.contains("invoice") }
        val hasDate = norm.any { it.contains("tanggal") || it == "tgl" || it == "tglfaktur" || it == "date" }
        val hasSalesMetric = norm.any {
            it.contains("qtypcs") || it == "qty" || it == "amount" || it == "total" || it == "netsales" || it.contains("gross")
        }
        val hasOutlet = norm.any {
            it.contains("outlet") || it.contains("pelanggan") || it.contains("customer") || it.contains("namatoko")
        }
        val hasProduct = norm.any {
            it == "pcode" || it.contains("kodeproduk") || it == "sku" || it.contains("namaproduk") || it == "produk" || it == "product"
        }
        val hasProductCatalogCols = norm.any {
            it.contains("subbrand") || it.contains("subrand") || it.contains("kemasan") || it.contains("isikarton") ||
                it.contains("hargacbp") || it.contains("cbp") || it.contains("divisi") || it.contains("kategori")
        }
        val hasDmpCols = norm.any {
            it.contains("alamat") || it.contains("address") || it.contains("kreditlimit") ||
                it.contains("namaclass") || it.contains("kodeclass") || it.contains("namachannel")
        }

        return when {
            hasInvoice || (hasDate && hasSalesMetric) || (hasOutlet && hasSalesMetric) ->
                ShareDetectedKind.LBP_SALES
            hasProduct && !hasOutlet && !hasInvoice && (hasProductCatalogCols || !hasSalesMetric) ->
                ShareDetectedKind.PRODUCT_MASTER
            hasOutlet && (hasDmpCols || !hasSalesMetric) ->
                ShareDetectedKind.DMP_OUTLET
            hasProduct ->
                ShareDetectedKind.PRODUCT_MASTER
            else ->
                ShareDetectedKind.LBP_SALES
        }
    }

    private fun buildTabularClassification(
        kind: ShareDetectedKind,
        formatLabel: String
    ): ShareClassificationResult {
        return when (kind) {
            ShareDetectedKind.DMP_OUTLET -> ShareClassificationResult(
                detectedKind = ShareDetectedKind.DMP_OUTLET,
                defaultTarget = ShareImportTarget.AUTO_LBP_DMP,
                previewSubtitle = "$formatLabel terdeteksi sebagai Master Outlet (DMP)"
            )
            ShareDetectedKind.PRODUCT_MASTER -> ShareClassificationResult(
                detectedKind = ShareDetectedKind.PRODUCT_MASTER,
                defaultTarget = ShareImportTarget.PRODUCT_MASTER,
                previewSubtitle = "$formatLabel terdeteksi sebagai Master Produk (SKU)"
            )
            else -> ShareClassificationResult(
                detectedKind = ShareDetectedKind.LBP_SALES,
                defaultTarget = ShareImportTarget.AUTO_LBP_DMP,
                previewSubtitle = "$formatLabel terdeteksi sebagai Data Penjualan (LBP)"
            )
        }
    }

    /**
     * Mengubah matriks sel hasil pembacaan Excel (.xlsx) menjadi teks pipe-delimited (`|`)
     * yang kompatibel langsung dengan M245Parser.streamParseCsvFile.
     */
    fun rowsToPipeDelimitedText(rows: List<List<String>>): String {
        val sb = StringBuilder(rows.size * 64)
        for (row in rows) {
            if (row.all { it.isBlank() }) continue
            for (i in row.indices) {
                if (i > 0) sb.append('|')
                val clean = row[i]
                    .replace('\r', ' ')
                    .replace('\n', ' ')
                    .replace('|', '/')
                    .trim()
                sb.append(clean)
            }
            sb.append('\n')
        }
        return sb.toString()
    }

    /**
     * Memecah file dump SQL menjadi daftar pernyataan SQL yang lengkap dengan tetap menjaga
     * titik koma di dalam string `'...'` dan melewati komentar `--` maupun `/* ... */`.
     */
    fun splitSqlStatements(sqlText: String): List<String> {
        val statements = ArrayList<String>()
        val buf = StringBuilder()
        var inSingleQuote = false
        var inDoubleQuote = false
        var inLineComment = false
        var inBlockComment = false
        val len = sqlText.length
        var i = 0

        while (i < len) {
            val c = sqlText[i]
            val next = if (i + 1 < len) sqlText[i + 1] else '\u0000'

            if (inLineComment) {
                if (c == '\n') inLineComment = false
                i++
                continue
            }
            if (inBlockComment) {
                if (c == '*' && next == '/') {
                    inBlockComment = false
                    i += 2
                } else {
                    i++
                }
                continue
            }

            if (!inSingleQuote && !inDoubleQuote) {
                if (c == '-' && next == '-') {
                    inLineComment = true
                    i += 2
                    continue
                }
                if (c == '/' && next == '*') {
                    inBlockComment = true
                    i += 2
                    continue
                }
            }

            if (c == '\'' && !inDoubleQuote) {
                buf.append(c)
                if (inSingleQuote && next == '\'') {
                    buf.append(next)
                    i += 2
                    continue
                }
                inSingleQuote = !inSingleQuote
                i++
                continue
            }

            if (c == '"' && !inSingleQuote) {
                inDoubleQuote = !inDoubleQuote
                buf.append(c)
                i++
                continue
            }

            if (c == ';' && !inSingleQuote && !inDoubleQuote) {
                val stmt = buf.toString().trim()
                if (stmt.isNotEmpty()) statements.add(stmt)
                buf.setLength(0)
                i++
                continue
            }

            buf.append(c)
            i++
        }

        val tail = buf.toString().trim()
        if (tail.isNotEmpty()) statements.add(tail)
        return statements
    }

    /**
     * Allowlist keamanan untuk eksekusi .sql dump di sandbox SQLite temporer:
     * hanya izinkan CREATE TABLE, CREATE INDEX, INSERT INTO, dan REPLACE INTO;
     * blokir ATTACH/PRAGMA/LOAD_EXTENSION/TRIGGER/VACUUM.
     */
    fun isAllowedRestoreSqlStatement(statement: String): Boolean {
        val trimmed = statement.trim()
        if (trimmed.isEmpty()) return false
        if (blockedSqlTokenRegex.containsMatchIn(trimmed)) return false
        return allowedSqlPrefixRegex.containsMatchIn(trimmed)
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "—"
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }

    private fun detectDelimiter(line: String): Char {
        val candidates = charArrayOf('|', ';', '\t', ',')
        var best = ','
        var bestCount = 0
        for (c in candidates) {
            val count = line.count { it == c }
            if (count > bestCount) {
                bestCount = count
                best = c
            }
        }
        return best
    }
}
