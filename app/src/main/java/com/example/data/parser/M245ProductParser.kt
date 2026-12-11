package com.example.data.parser

import android.util.Xml
import com.example.data.local.ProductMasterEntity
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.Locale
import java.util.zip.ZipInputStream
import org.xmlpull.v1.XmlPullParser

data class ParsedProductMasterResult(
    val products: List<ProductMasterEntity>,
    val errors: List<ParseError>
)

/**
 * Native parser for Master Data Produk supporting:
 * - Excel .xlsx (via ZipInputStream + XmlPullParser, no heavy POI library)
 * - CSV / TSV / Semicolon / Pipe delimited text files
 * Auto-detects Indonesian and English column aliases.
 */
object M245ProductParser {

    private val nonAlphaNum = Regex("[^a-z0-9]")
    private val cartonRegex = Regex("(?:CAR|CTN|KRT)\\s*/\\s*(\\d+)", RegexOption.IGNORE_CASE)
    private val cellColRegex = Regex("^([A-Za-z]+)")

    fun parseStream(fileName: String, inputStream: InputStream): ParsedProductMasterResult {
        val bytes = inputStream.readBytes()
        if (bytes.isEmpty()) {
            throw IllegalArgumentException("File '$fileName' kosong.")
        }
        val isZip = bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            (bytes[2] == 0x03.toByte() || bytes[2] == 0x05.toByte())

        val rows: List<List<String>> = if (isZip || fileName.lowercase(Locale.ROOT).endsWith(".xlsx")) {
            parseXlsxRows(bytes)
        } else {
            val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
            parseDelimitedRows(text)
        }

        if (rows.isEmpty()) {
            throw IllegalArgumentException("Tidak ditemukan baris data produk pada '$fileName'.")
        }
        return mapRowsToProducts(fileName, rows)
    }

    private fun parseXlsxRows(bytes: ByteArray): List<List<String>> {
        var sharedStringsBytes: ByteArray? = null
        var firstSheetBytes: ByteArray? = null
        var fallbackSheetBytes: ByteArray? = null

        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val name = entry.name.lowercase(Locale.ROOT)
                when {
                    name == "xl/sharedstrings.xml" -> sharedStringsBytes = zis.readBytes()
                    name == "xl/worksheets/sheet1.xml" -> firstSheetBytes = zis.readBytes()
                    name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml") && fallbackSheetBytes == null -> {
                        fallbackSheetBytes = zis.readBytes()
                    }
                }
                zis.closeEntry()
            }
        }

        val sheetBytes = firstSheetBytes ?: fallbackSheetBytes
            ?: throw IllegalArgumentException("Sheet Excel (.xlsx) tidak ditemukan di dalam file.")

        val sharedStrings = sharedStringsBytes?.let { parseSharedStrings(it) } ?: emptyList()
        return parseWorksheetXml(sheetBytes, sharedStrings)
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val result = ArrayList<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        var inSi = false
        var inT = false
        val current = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "si" -> {
                            inSi = true
                            current.setLength(0)
                        }
                        "t" -> if (inSi) inT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inSi && inT) current.append(parser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "t" -> inT = false
                        "si" -> {
                            inSi = false
                            result.add(current.toString())
                        }
                    }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseWorksheetXml(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = ArrayList<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        var currentRow: MutableList<String>? = null
        var currentColIdx = -1
        var cellType = ""
        var inValue = false
        var inInlineT = false
        val valueBuf = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> {
                            currentRow = ArrayList()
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
                            if (row != null && currentColIdx >= 0) {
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
                                rows.add(row)
                            }
                            currentRow = null
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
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

    private fun parseDelimitedRows(text: String): List<List<String>> {
        val lines = text.lineSequence().map { it.trimEnd('\r') }.filter { it.isNotBlank() }.toList()
        if (lines.isEmpty()) return emptyList()
        val sample = lines.take(5)
        val candidates = listOf('\t', ';', ',', '|')
        val delimiter = candidates.maxByOrNull { delim ->
            sample.sumOf { line -> countUnquoted(line, delim) }
        } ?: ','
        return lines.map { splitLine(it, delimiter) }
    }

    private fun countUnquoted(line: String, delim: Char): Int {
        var inQuotes = false
        var count = 0
        for (ch in line) {
            if (ch == '"') inQuotes = !inQuotes
            else if (ch == delim && !inQuotes) count++
        }
        return count
    }

    private fun splitLine(line: String, delim: Char): List<String> {
        val out = ArrayList<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        sb.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delim && !inQuotes -> {
                    out.add(sb.toString().trim())
                    sb.setLength(0)
                }
                else -> sb.append(ch)
            }
            i++
        }
        out.add(sb.toString().trim())
        return out
    }

    private fun mapRowsToProducts(
        fileName: String,
        rows: List<List<String>>
    ): ParsedProductMasterResult {
        val now = System.currentTimeMillis()
        val headerIdx = findHeaderRowIndex(rows)
        val hasHeader = headerIdx >= 0
        val colMap: Map<String, Int> = if (hasHeader) {
            rows[headerIdx].mapIndexedNotNull { idx, h ->
                val n = norm(h)
                if (n.isNotEmpty()) n to idx else null
            }.toMap()
        } else {
            emptyMap()
        }

        val pcodeCol = findCol(
            colMap,
            "pcode", "kodeproduk", "kode", "sku", "kodesku", "itemcode", "productcode", "barcode", "plu", "idproduk", "kodebarang"
        )
        val nameCol = findCol(
            colMap,
            "namaproduk", "productname", "produk", "product", "namabarang", "barang", "nama", "name", "itemname", "deskripsi", "description", "namasku", "item"
        )
        val divisiCol = findCol(colMap, "divisi", "division", "kategori", "category", "principal", "group", "grup")
        val subbrandCol = findCol(colMap, "subbrand", "brand", "merk", "merek", "namasubbrand", "subbrandname")
        val kemasanCol = findCol(colMap, "kemasan", "packaging", "pack", "ukuran", "size")
        val unitCol = findCol(colMap, "unit", "satuan", "uom", "satuandasar")
        val isiCol = findCol(colMap, "isipercarton", "isikarton", "isi", "cartonfactor", "konversi", "pcspercarton", "isictn", "factor")
        val priceCol = findCol(colMap, "pricecarton", "hargakarton", "hargactn", "harga", "price", "hargajual", "het", "hna", "hargabeli")

        val startRow = if (hasHeader) headerIdx + 1 else 0
        val map = LinkedHashMap<String, ProductMasterEntity>()
        val errors = mutableListOf<ParseError>()

        for (i in startRow until rows.size) {
            val row = rows[i]
            if (row.all { it.isBlank() }) continue

            val rawPcode = when {
                pcodeCol != null -> row.getOrNull(pcodeCol).orEmpty().trim()
                !hasHeader && row.size >= 2 -> row[0].trim()
                else -> ""
            }
            val rawName = when {
                nameCol != null -> row.getOrNull(nameCol).orEmpty().trim()
                !hasHeader && row.size >= 2 -> row[1].trim()
                !hasHeader && row.size == 1 -> row[0].trim()
                pcodeCol != null -> row.getOrNull(pcodeCol + 1).orEmpty().trim()
                else -> ""
            }

            if (rawPcode.isBlank() && rawName.isBlank()) {
                errors.add(ParseError(fileName, i + 1, "Kode dan nama produk kosong", row.joinToString(" | ").take(120)))
                continue
            }

            val cleanName = rawName.ifBlank { rawPcode }
            val cleanPcode = rawPcode.ifBlank { generateAutoPcode(cleanName) }
            val divisi = divisiCol?.let { row.getOrNull(it)?.trim() }.orEmpty().ifBlank { "—" }
            val subbrand = subbrandCol?.let { row.getOrNull(it)?.trim() }.orEmpty().ifBlank { "—" }
            val kemasan = kemasanCol?.let { row.getOrNull(it)?.trim() }.orEmpty()
            val unit = unitCol?.let { row.getOrNull(it)?.trim() }.orEmpty().ifBlank { "carton" }
            val parsedIsi = isiCol?.let { parseDouble(row.getOrNull(it)) } ?: 0.0
            val isi = if (parsedIsi > 0.0) parsedIsi else extractCartonFactor(kemasan)
            val price = priceCol?.let { parseDouble(row.getOrNull(it)) } ?: 0.0

            map[cleanPcode.uppercase(Locale.ROOT)] = ProductMasterEntity(
                pcode = cleanPcode,
                productName = cleanName,
                divisi = divisi,
                subbrand = subbrand,
                kemasan = kemasan,
                unit = unit,
                isiPerCarton = isi,
                priceCarton = price,
                sourceFile = fileName,
                updatedAt = now
            )
        }

        if (map.isEmpty()) {
            throw IllegalArgumentException("Tidak ada SKU valid yang berhasil dibaca dari '$fileName'.")
        }

        return ParsedProductMasterResult(
            products = map.values.toList(),
            errors = errors
        )
    }

    private fun findHeaderRowIndex(rows: List<List<String>>): Int {
        val headerTokens = setOf(
            "pcode", "kodeproduk", "kode", "sku", "kodesku", "itemcode", "productcode", "kodebarang",
            "namaproduk", "productname", "produk", "product", "namabarang", "nama", "name", "itemname",
            "divisi", "subbrand", "brand", "kemasan", "satuan", "unit", "harga", "price"
        )
        val limit = rows.size.coerceAtMost(8)
        for (i in 0 until limit) {
            val matches = rows[i].count { cell -> norm(cell) in headerTokens }
            if (matches >= 2) return i
        }
        // Fallback single strong header column
        for (i in 0 until limit) {
            if (rows[i].any { norm(it) in setOf("namaproduk", "productname", "pcode", "kodeproduk") }) {
                return i
            }
        }
        return -1
    }

    private fun findCol(colMap: Map<String, Int>, vararg aliases: String): Int? {
        for (a in aliases) {
            colMap[a]?.let { return it }
        }
        for (a in aliases) {
            colMap.entries.firstOrNull { it.key.contains(a) }?.let { return it.value }
        }
        return null
    }

    private fun norm(s: String): String = s.lowercase(Locale.ROOT).replace(nonAlphaNum, "")

    private fun generateAutoPcode(name: String): String {
        val slug = name.uppercase(Locale.ROOT)
            .replace(Regex("[^A-Z0-9]+"), "_")
            .trim('_')
            .take(24)
        return "SKU_${slug.ifBlank { "ITEM" }}"
    }

    private fun extractCartonFactor(kemasan: String): Double {
        return cartonRegex.find(kemasan)?.groupValues?.getOrNull(1)?.toDoubleOrNull() ?: 0.0
    }

    private fun parseDouble(raw: String?): Double {
        if (raw.isNullOrBlank()) return 0.0
        var s = raw.trim().replace("Rp", "", ignoreCase = true).replace(" ", "")
        if (s.contains('.') && s.contains(',')) {
            s = if (s.lastIndexOf(',') > s.lastIndexOf('.')) {
                s.replace(".", "").replace(',', '.')
            } else {
                s.replace(",", "")
            }
        } else if (s.contains(',')) {
            s = s.replace(',', '.')
        }
        return s.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
    }
}
