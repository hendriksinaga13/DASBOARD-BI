package com.example.data.parser

import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.OutletMasterEntity
import com.example.data.local.TransactionEntity
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToLong
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/**
 * Large-Data Offline Engine Helpers:
 * 1. Streaming Excel .xlsx reader (ZipFile + XmlPullParser, bounded RAM)
 * 2. Compact transaction deduplication fingerprint
 * 3. High-throughput SQLite compiled-statement batch writer
 * 4. Standard ZIP backup compression & safe auto-extraction
 * 5. Import validation error CSV formatter
 */
object M245LargeDataEngine {

    private val cellColRegex = Regex("^([A-Za-z]+)")

    // ── 1. Streaming Excel .xlsx Reader ──────────────────────────────────────

    /**
     * Peeks up to [maxRows] non-empty rows from the first worksheet of an .xlsx file
     * without loading the entire worksheet into memory.
     */
    fun peekXlsxRows(xlsxFile: File, maxRows: Int = 25): List<List<String>> {
        val result = ArrayList<List<String>>(maxRows)
        streamXlsxRows(
            xlsxFile = xlsxFile,
            maxRows = maxRows,
            isCancelled = { false }
        ) { _, cells ->
            result.add(cells)
        }
        return result
    }

    /**
     * Streams rows directly from an .xlsx file on disk using [ZipFile] + [XmlPullParser].
     * Uses constant memory for the worksheet XML stream instead of reading the entire file
     * into a ByteArray or building an intermediate giant String.
     */
    fun streamXlsxRows(
        xlsxFile: File,
        maxRows: Int = Int.MAX_VALUE,
        isCancelled: () -> Boolean = { false },
        onRow: (rowNumber: Int, cells: List<String>) -> Unit
    ) {
        ZipFile(xlsxFile).use { zip ->
            val sharedStrings = readSharedStringsFromZip(zip, isCancelled)
            val sheetEntry = findPrimaryWorksheetEntry(zip)
                ?: throw IllegalArgumentException("Worksheet Excel tidak ditemukan di dalam file .xlsx.")

            zip.getInputStream(sheetEntry).use { rawStream ->
                BufferedInputStream(rawStream, 64 * 1024).use { buffered ->
                    val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
                    val parser = factory.newPullParser()
                    parser.setInput(buffered, "UTF-8")

                    var currentRow: ArrayList<String>? = null
                    var currentColIdx = -1
                    var cellType = ""
                    var inValue = false
                    var inInlineT = false
                    val valueBuf = StringBuilder(64)
                    var emittedRows = 0
                    var physicalRowNum = 0

                    var event = parser.eventType
                    while (event != XmlPullParser.END_DOCUMENT) {
                        if (isCancelled()) throw CancellationException("Impor dibatalkan oleh pengguna.")
                        when (event) {
                            XmlPullParser.START_TAG -> {
                                when (parser.name) {
                                    "row" -> {
                                        physicalRowNum++
                                        currentRow = ArrayList(28)
                                        currentColIdx = -1
                                    }
                                    "c" -> {
                                        cellType = parser.getAttributeValue(null, "t").orEmpty()
                                        val ref = parser.getAttributeValue(null, "r").orEmpty()
                                        currentColIdx = columnRefToIndex(ref, currentColIdx + 1)
                                        valueBuf.setLength(0)
                                    }
                                    "v" -> inValue = true
                                    "t" -> if (cellType == "inlineStr") inInlineT = true
                                }
                            }
                            XmlPullParser.TEXT -> {
                                if (inValue || inInlineT) {
                                    valueBuf.append(parser.text.orEmpty())
                                }
                            }
                            XmlPullParser.END_TAG -> {
                                when (parser.name) {
                                    "v" -> inValue = false
                                    "t" -> inInlineT = false
                                    "c" -> {
                                        val row = currentRow
                                        if (row != null && currentColIdx >= 0 && currentColIdx < 256) {
                                            while (row.size <= currentColIdx) row.add("")
                                            val raw = valueBuf.toString().trim()
                                            val resolved = when (cellType) {
                                                "s" -> raw.toIntOrNull()?.let { idx ->
                                                    sharedStrings.getOrNull(idx).orEmpty()
                                                } ?: raw
                                                else -> raw
                                            }
                                            row[currentColIdx] = resolved.trim()
                                        }
                                        cellType = ""
                                    }
                                    "row" -> {
                                        val row = currentRow
                                        if (row != null && row.any { it.isNotBlank() }) {
                                            onRow(physicalRowNum, row)
                                            emittedRows++
                                            if (emittedRows >= maxRows) return
                                        }
                                        currentRow = null
                                    }
                                }
                            }
                        }
                        event = parser.next()
                    }
                }
            }
        }
    }

    private fun findPrimaryWorksheetEntry(zip: ZipFile): ZipEntry? {
        val exact = zip.getEntry("xl/worksheets/sheet1.xml")
        if (exact != null) return exact
        val entries = zip.entries()
        var best: ZipEntry? = null
        while (entries.hasMoreElements()) {
            val e = entries.nextElement()
            val name = e.name.lowercase(Locale.ROOT)
            if (name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml")) {
                if (best == null || name < best.name.lowercase(Locale.ROOT)) {
                    best = e
                }
            }
        }
        return best
    }

    private fun readSharedStringsFromZip(
        zip: ZipFile,
        isCancelled: () -> Boolean
    ): List<String> {
        val entry = zip.getEntry("xl/sharedStrings.xml") ?: return emptyList()
        val result = ArrayList<String>(4096)
        zip.getInputStream(entry).use { rawStream ->
            BufferedInputStream(rawStream, 64 * 1024).use { buffered ->
                val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
                val parser = factory.newPullParser()
                parser.setInput(buffered, "UTF-8")

                var inSi = false
                var inT = false
                val sb = StringBuilder(64)
                var event = parser.eventType
                var checkCounter = 0
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (++checkCounter % 1024 == 0 && isCancelled()) {
                        throw CancellationException("Impor dibatalkan oleh pengguna.")
                    }
                    when (event) {
                        XmlPullParser.START_TAG -> {
                            when (parser.name) {
                                "si" -> {
                                    inSi = true
                                    sb.setLength(0)
                                }
                                "t" -> if (inSi) inT = true
                            }
                        }
                        XmlPullParser.TEXT -> {
                            if (inSi && inT) sb.append(parser.text.orEmpty())
                        }
                        XmlPullParser.END_TAG -> {
                            when (parser.name) {
                                "t" -> inT = false
                                "si" -> {
                                    result.add(sb.toString())
                                    inSi = false
                                }
                            }
                        }
                    }
                    event = parser.next()
                }
            }
        }
        return result
    }

    private fun columnRefToIndex(ref: String, fallback: Int): Int {
        val letters = cellColRegex.find(ref)?.groupValues?.getOrNull(1)?.uppercase(Locale.ROOT)
            ?: return fallback
        var col = 0
        for (ch in letters) {
            col = col * 26 + (ch - 'A' + 1)
        }
        return (col - 1).coerceAtLeast(0)
    }

    // ── 2. Deduplication Fingerprint ─────────────────────────────────────────

    /**
     * Compact dedup fingerprint identifying a unique invoice line item.
     * Prevents accidental double-counting when overlapping LBP files are imported.
     */
    fun transactionDedupKey(tx: TransactionEntity): String {
        val inv = tx.invoice.trim().uppercase(Locale.ROOT)
        val pc = tx.pcode.trim().uppercase(Locale.ROOT)
        val totalCents = (tx.total * 100.0).roundToLong()
        val qtyScaled = (tx.qty * 100.0).roundToLong()
        return "${tx.day}|$inv|${tx.outletKey}|$pc|${tx.tt}|$qtyScaled|$totalCents"
    }

    /**
     * Loads existing dedup fingerprints from SQLite for transactions belonging to other files,
     * bounded to the last [maxKeys] rows to guarantee safe RAM even on massive databases.
     */
    fun loadExistingDedupKeys(
        db: SupportSQLiteDatabase,
        excludeFileName: String,
        maxKeys: Int = 300_000
    ): HashSet<String> {
        val set = HashSet<String>(minOf(maxKeys, 16_384))
        runCatching {
            db.query(
                """
                SELECT day, invoice, outletKey, pcode, tt, qty, total
                FROM transactions
                WHERE fileName != ?
                ORDER BY id DESC
                LIMIT ?
                """.trimIndent(),
                arrayOf<Any>(excludeFileName, maxKeys)
            ).use { c ->
                while (c.moveToNext()) {
                    val day = c.getString(0).orEmpty()
                    val inv = c.getString(1).orEmpty().trim().uppercase(Locale.ROOT)
                    val oKey = c.getString(2).orEmpty()
                    val pc = c.getString(3).orEmpty().trim().uppercase(Locale.ROOT)
                    val tt = c.getString(4).orEmpty()
                    val qtyScaled = (c.getDouble(5) * 100.0).roundToLong()
                    val totalCents = (c.getDouble(6) * 100.0).roundToLong()
                    set.add("$day|$inv|$oKey|$pc|$tt|$qtyScaled|$totalCents")
                }
            }
        }
        return set
    }

    // ── 3. High-Throughput Compiled SQLite Batch Writer ──────────────────────

    private const val INSERT_TX_SQL = """
        INSERT INTO transactions (
            fileName, day, periode, week, invoice, tt,
            salesman, salesTeam, rayon, outletNo, outlet, outletKey, tipe,
            pcode, product, kemasan, cartonFactor, subbrand, divisi,
            qty, netQty, qtyCarton, netCarton,
            amount, disc, disc1kh, pro, total,
            channel, kabupaten, kecamatan, kelurahan
        ) VALUES (
            ?, ?, ?, ?, ?, ?,
            ?, ?, ?, ?, ?, ?, ?,
            ?, ?, ?, ?, ?, ?,
            ?, ?, ?, ?,
            ?, ?, ?, ?, ?,
            ?, ?, ?, ?
        )
    """

    private const val UPSERT_OUTLET_SQL = """
        INSERT OR REPLACE INTO outlet_master (
            outletKey, fileName, outletNo, outlet, rayon,
            kabupaten, kecamatan, kelurahan, tipe, grup,
            channel, salesman, salesTeam, kreditLimit
        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
    """

    /**
     * Inserts a batch of [TransactionEntity] rows using a single compiled statement
     * inside an explicit SQLite transaction (3-5x faster than Room per-row wrappers).
     */
    fun insertTransactionsFast(
        db: SupportSQLiteDatabase,
        rows: List<TransactionEntity>
    ) {
        if (rows.isEmpty()) return
        db.beginTransaction()
        val stmt = db.compileStatement(INSERT_TX_SQL)
        try {
            for (t in rows) {
                stmt.clearBindings()
                stmt.bindString(1, t.fileName)
                stmt.bindString(2, t.day)
                stmt.bindString(3, t.periode)
                stmt.bindString(4, t.week)
                stmt.bindString(5, t.invoice)
                stmt.bindString(6, t.tt)
                stmt.bindString(7, t.salesman)
                stmt.bindString(8, t.salesTeam)
                stmt.bindString(9, t.rayon)
                stmt.bindString(10, t.outletNo)
                stmt.bindString(11, t.outlet)
                stmt.bindString(12, t.outletKey)
                stmt.bindString(13, t.tipe)
                stmt.bindString(14, t.pcode)
                stmt.bindString(15, t.product)
                stmt.bindString(16, t.kemasan)
                stmt.bindDouble(17, t.cartonFactor)
                stmt.bindString(18, t.subbrand)
                stmt.bindString(19, t.divisi)
                stmt.bindDouble(20, t.qty)
                stmt.bindDouble(21, t.netQty)
                stmt.bindDouble(22, t.qtyCarton)
                stmt.bindDouble(23, t.netCarton)
                stmt.bindDouble(24, t.amount)
                stmt.bindDouble(25, t.disc)
                stmt.bindDouble(26, t.disc1kh)
                stmt.bindDouble(27, t.pro)
                stmt.bindDouble(28, t.total)
                stmt.bindString(29, t.channel)
                stmt.bindString(30, t.kabupaten)
                stmt.bindString(31, t.kecamatan)
                stmt.bindString(32, t.kelurahan)
                stmt.executeInsert()
            }
            db.setTransactionSuccessful()
        } finally {
            runCatching { stmt.close() }
            db.endTransaction()
        }
    }

    /**
     * Upserts a batch of [OutletMasterEntity] rows using a compiled statement inside
     * a single explicit SQLite transaction.
     */
    fun upsertOutletsFast(
        db: SupportSQLiteDatabase,
        outlets: List<OutletMasterEntity>
    ) {
        if (outlets.isEmpty()) return
        db.beginTransaction()
        val stmt = db.compileStatement(UPSERT_OUTLET_SQL)
        try {
            for (o in outlets) {
                stmt.clearBindings()
                stmt.bindString(1, o.outletKey)
                stmt.bindString(2, o.fileName)
                stmt.bindString(3, o.outletNo)
                stmt.bindString(4, o.outlet)
                stmt.bindString(5, o.rayon)
                stmt.bindString(6, o.kabupaten)
                stmt.bindString(7, o.kecamatan)
                stmt.bindString(8, o.kelurahan)
                stmt.bindString(9, o.tipe)
                stmt.bindString(10, o.grup)
                stmt.bindString(11, o.channel)
                stmt.bindString(12, o.salesman)
                stmt.bindString(13, o.salesTeam)
                stmt.bindDouble(14, o.kreditLimit)
                stmt.executeInsert()
            }
            db.setTransactionSuccessful()
        } finally {
            runCatching { stmt.close() }
            db.endTransaction()
        }
    }

    // ── 4. Compressed ZIP Backup & Safe Auto-Extraction ──────────────────────

    fun isZipHeader(bytes: ByteArray): Boolean {
        return bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            bytes[2] == 0x03.toByte() &&
            bytes[3] == 0x04.toByte()
    }

    /**
     * Compresses a single database file into a standard ZIP archive with 64 KB streaming buffer.
     * Typically reduces SQLite backups by 70-85%.
     */
    fun compressFileToZip(
        sourceFile: File,
        zipFile: File,
        entryName: String = sourceFile.name
    ): File {
        zipFile.parentFile?.mkdirs()
        if (zipFile.exists()) zipFile.delete()
        ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile), 64 * 1024)).use { zos ->
            zos.setLevel(Deflater.DEFAULT_COMPRESSION)
            zos.putNextEntry(ZipEntry(entryName))
            BufferedInputStream(FileInputStream(sourceFile), 64 * 1024).use { bis ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val read = bis.read(buf)
                    if (read <= 0) break
                    zos.write(buf, 0, read)
                }
            }
            zos.closeEntry()
        }
        return zipFile
    }

    /**
     * Safely extracts the first supported database payload (.db / .sqlite / .sqlite3 / .sql / .json)
     * from a compressed ZIP backup into [destDir], guarding against zip-slip path traversal.
     */
    fun extractBackupFromZip(zipFile: File, destDir: File): Pair<File, String> {
        destDir.mkdirs()
        val supportedExts = setOf("db", "sqlite", "sqlite3", "m245db", "sql", "json")
        ZipInputStream(BufferedInputStream(FileInputStream(zipFile), 64 * 1024)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val cleanName = entry.name.substringAfterLast('/').substringAfterLast('\\').trim()
                    val ext = cleanName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    if (cleanName.isNotEmpty() && ext in supportedExts) {
                        val safeOut = File(destDir, "unzipped_${System.currentTimeMillis()}.$ext")
                        val canonicalDest = destDir.canonicalPath
                        if (!safeOut.canonicalPath.startsWith(canonicalDest)) {
                            throw SecurityException("Path arsip ZIP tidak valid.")
                        }
                        BufferedOutputStream(FileOutputStream(safeOut), 64 * 1024).use { bos ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                val read = zis.read(buf)
                                if (read <= 0) break
                                bos.write(buf, 0, read)
                            }
                        }
                        return safeOut to cleanName
                    }
                }
                entry = zis.nextEntry
            }
        }
        throw IllegalArgumentException(
            "Arsip ZIP tidak berisi file backup database (.db / .sqlite / .sql / .json) yang valid."
        )
    }

    // ── 5. Import Validation Error CSV Builder ───────────────────────────────

    fun buildParseErrorsCsv(errors: List<ParseError>): Pair<List<String>, List<List<String>>> {
        val headers = listOf("Nama File", "Nomor Baris", "Alasan Error", "Cuplikan Data Mentah")
        val rows = errors.map { err ->
            listOf(
                err.fileName,
                err.line.toString(),
                err.reason,
                err.raw
            )
        }
        return headers to rows
    }
}
