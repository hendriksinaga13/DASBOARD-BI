package com.example.domain

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin native OpenXML (.xlsx) workbook generator.
 * Produces genuine Microsoft Excel workbooks with Forest Slate (#1F4E46) styled headers,
 * Warm Linen metadata banner, numeric cell types (SUM-ready), frozen header panes,
 * and auto-fitted column widths — zero heavy external dependencies.
 */
object M245ExcelXlsxWriter {

    data class XlsxSheet(
        val name: String,
        val title: String,
        val subtitle: String = "",
        val filterSummary: String = "",
        val kpis: List<Pair<String, String>> = emptyList(),
        val headers: List<String>,
        val rows: List<List<Any?>>,
        val decimalColumnIndices: Set<Int> = emptySet()
    )

    fun writeWorkbook(
        outputDir: File,
        fileName: String,
        sheets: List<XlsxSheet>
    ): File {
        require(sheets.isNotEmpty()) { "Minimal 1 sheet diperlukan untuk membuat file Excel (.xlsx)." }
        outputDir.mkdirs()
        val safeName = if (fileName.endsWith(".xlsx", ignoreCase = true)) fileName else "$fileName.xlsx"
        val outFile = File(outputDir, safeName)

        val normalizedNames = deduplicateSheetNames(sheets.map { sanitizeSheetName(it.name) })

        ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zip ->
            writeEntry(zip, "[Content_Types].xml", buildContentTypesXml(sheets.size))
            writeEntry(zip, "_rels/.rels", buildRootRelsXml())
            writeEntry(zip, "xl/workbook.xml", buildWorkbookXml(normalizedNames))
            writeEntry(zip, "xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(sheets.size))
            writeEntry(zip, "xl/styles.xml", buildStylesXml())

            sheets.forEachIndexed { index, sheet ->
                writeEntry(
                    zip,
                    "xl/worksheets/sheet${index + 1}.xml",
                    buildWorksheetXml(sheet, isFirstSheet = index == 0)
                )
            }
        }
        return outFile
    }

    private fun writeEntry(zip: ZipOutputStream, entryName: String, content: String) {
        zip.putNextEntry(ZipEntry(entryName))
        zip.write(content.toByteArray(StandardCharsets.UTF_8))
        zip.closeEntry()
    }

    private fun sanitizeSheetName(raw: String): String {
        val cleaned = raw
            .replace(Regex("[\\\\/?*\\[\\]:]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { "Laporan" }
        return if (cleaned.length > 31) cleaned.substring(0, 31).trim() else cleaned
    }

    private fun deduplicateSheetNames(names: List<String>): List<String> {
        val used = HashSet<String>()
        return names.map { base ->
            var candidate = base
            var suffix = 2
            while (!used.add(candidate.lowercase(Locale.ROOT))) {
                val tag = " $suffix"
                val maxBase = max(1, 31 - tag.length)
                candidate = base.take(maxBase).trim() + tag
                suffix++
            }
            candidate
        }
    }

    private fun buildContentTypesXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
        append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
        append("""<Default Extension="xml" ContentType="application/xml"/>""")
        append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
        append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
        for (i in 1..sheetCount) {
            append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        }
        append("</Types>")
    }

    private fun buildRootRelsXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private fun buildWorkbookXml(sheetNames: List<String>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("<sheets>")
        sheetNames.forEachIndexed { idx, name ->
            val id = idx + 1
            append("""<sheet name="${escapeXml(name)}" sheetId="$id" r:id="rId$id"/>""")
        }
        append("</sheets>")
        append("</workbook>")
    }

    private fun buildWorkbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("</Relationships>")
    }

    /**
     * Style indices (cellXfs):
     * 0 = Default body
     * 1 = Title banner (Forest Slate #1F4E46, Bold White 13pt)
     * 2 = Subtitle / Filter meta (Warm Linen #F6F4EF, Italic #55615D 9.5pt)
     * 3 = Table header (Forest Slate #1F4E46, Bold White 10.5pt, border, wrap)
     * 4 = Body text white (border)
     * 5 = Body text zebra Soft Oat #FAF8F3 (border)
     * 6 = Body integer white (#,##0)
     * 7 = Body integer zebra (#,##0)
     * 8 = Body decimal white (#,##0.00)
     * 9 = Body decimal zebra (#,##0.00)
     * 10 = KPI label (Sage Tint #EBF3F0, Bold #1F4E46)
     * 11 = KPI value (White, Bold #1C2321)
     */
    private fun buildStylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <numFmts count="2">
    <numFmt numFmtId="164" formatCode="#,##0"/>
    <numFmt numFmtId="165" formatCode="#,##0.00"/>
  </numFmts>
  <fonts count="6">
    <font><sz val="10"/><color rgb="FF1C2321"/><name val="Calibri"/></font>
    <font><b/><sz val="13"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><i/><sz val="9.5"/><color rgb="FF55615D"/><name val="Calibri"/></font>
    <font><b/><sz val="10.5"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><b/><sz val="9.5"/><color rgb="FF1F4E46"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF1C2321"/><name val="Calibri"/></font>
  </fonts>
  <fills count="6">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF1F4E46"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFF6F4EF"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFAF8F3"/><bgColor indexed="64"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFEBF3F0"/><bgColor indexed="64"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border>
      <left style="thin"><color rgb="FFE0DBD0"/></left>
      <right style="thin"><color rgb="FFE0DBD0"/></right>
      <top style="thin"><color rgb="FFE0DBD0"/></top>
      <bottom style="thin"><color rgb="FFE0DBD0"/></bottom>
      <diagonal/>
    </border>
  </borders>
  <cellStyleXfs count="1">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0"/>
  </cellStyleXfs>
  <cellXfs count="12">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment vertical="center" horizontal="left"/></xf>
    <xf numFmtId="0" fontId="2" fillId="3" borderId="0" xfId="0" applyFont="1" applyFill="1" applyAlignment="1"><alignment vertical="center" horizontal="left"/></xf>
    <xf numFmtId="0" fontId="3" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" horizontal="left" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" horizontal="left"/></xf>
    <xf numFmtId="0" fontId="0" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" horizontal="left"/></xf>
    <xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" horizontal="right"/></xf>
    <xf numFmtId="164" fontId="0" fillId="4" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" horizontal="right"/></xf>
    <xf numFmtId="165" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" horizontal="right"/></xf>
    <xf numFmtId="165" fontId="0" fillId="4" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" horizontal="right"/></xf>
    <xf numFmtId="0" fontId="4" fillId="5" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" horizontal="left"/></xf>
    <xf numFmtId="0" fontId="5" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" horizontal="right"/></xf>
  </cellXfs>
</styleSheet>"""

    private fun buildWorksheetXml(sheet: XlsxSheet, isFirstSheet: Boolean = false): String {
        val colCount = max(sheet.headers.size, 2)
        val colWidths = DoubleArray(colCount) { 12.0 }

        sheet.headers.forEachIndexed { c, h ->
            colWidths[c] = max(colWidths[c], (h.length + 4).toDouble())
        }
        val sampleRows = if (sheet.rows.size > 400) sheet.rows.take(400) else sheet.rows
        for (row in sampleRows) {
            row.forEachIndexed { c, value ->
                if (c < colCount && value != null) {
                    val strLen = when (value) {
                        is Double, is Float -> 14
                        is Long, is Int -> 12
                        else -> value.toString().length
                    }
                    colWidths[c] = max(colWidths[c], (strLen + 3).toDouble())
                }
            }
        }
        for (c in 0 until colCount) {
            colWidths[c] = min(44.0, max(11.0, colWidths[c]))
        }

        val merges = mutableListOf<String>()
        val rowsXml = StringBuilder(min(sheet.rows.size * 180 + 2048, 2_000_000))
        var rowNum = 1
        val lastColLetter = colIndexToLetter(colCount - 1)

        // Row 1: Title banner
        rowsXml.append("""<row r="$rowNum" ht="26" customHeight="1">""")
        rowsXml.append(inlineStringCell("A$rowNum", sheet.title, styleIndex = 1))
        for (c in 1 until colCount) {
            rowsXml.append("""<c r="${colIndexToLetter(c)}$rowNum" s="1"/>""")
        }
        rowsXml.append("</row>")
        if (colCount > 1) merges.add("A$rowNum:$lastColLetter$rowNum")
        rowNum++

        // Row 2: Subtitle / Filter summary
        val metaLine = listOf(sheet.subtitle, sheet.filterSummary)
            .filter { it.isNotBlank() }
            .joinToString("  •  ")
        if (metaLine.isNotBlank()) {
            rowsXml.append("""<row r="$rowNum" ht="19" customHeight="1">""")
            rowsXml.append(inlineStringCell("A$rowNum", metaLine, styleIndex = 2))
            for (c in 1 until colCount) {
                rowsXml.append("""<c r="${colIndexToLetter(c)}$rowNum" s="2"/>""")
            }
            rowsXml.append("</row>")
            if (colCount > 1) merges.add("A$rowNum:$lastColLetter$rowNum")
            rowNum++
        }

        // Optional compact KPI strip (2 pairs per row if colCount >= 4, else 1 pair per row)
        if (sheet.kpis.isNotEmpty()) {
            val pairsPerRow = if (colCount >= 4) 2 else 1
            val chunks = sheet.kpis.chunked(pairsPerRow)
            for (chunk in chunks) {
                rowsXml.append("""<row r="$rowNum" ht="20" customHeight="1">""")
                chunk.forEachIndexed { idx, (label, value) ->
                    val baseCol = idx * 2
                    rowsXml.append(inlineStringCell("${colIndexToLetter(baseCol)}$rowNum", label, styleIndex = 10))
                    rowsXml.append(inlineStringCell("${colIndexToLetter(baseCol + 1)}$rowNum", value, styleIndex = 11))
                    colWidths[baseCol] = max(colWidths[baseCol], min(36.0, (label.length + 3).toDouble()))
                    colWidths[baseCol + 1] = max(colWidths[baseCol + 1], min(30.0, (value.length + 3).toDouble()))
                }
                rowsXml.append("</row>")
                rowNum++
            }
            // Blank breathing row before table header
            rowsXml.append("""<row r="$rowNum" ht="8" customHeight="1"/>""")
            rowNum++
        }

        val headerRowNum = rowNum
        // Table Header Row
        rowsXml.append("""<row r="$rowNum" ht="24" customHeight="1">""")
        sheet.headers.forEachIndexed { c, header ->
            rowsXml.append(inlineStringCell("${colIndexToLetter(c)}$rowNum", header, styleIndex = 3))
        }
        rowsXml.append("</row>")
        rowNum++

        // Data Rows
        sheet.rows.forEachIndexed { rIdx, row ->
            val isZebra = rIdx % 2 == 1
            rowsXml.append("""<row r="$rowNum" ht="19" customHeight="1">""")
            for (c in 0 until sheet.headers.size) {
                val cellRef = "${colIndexToLetter(c)}$rowNum"
                val raw = row.getOrNull(c)
                when (raw) {
                    null -> rowsXml.append(inlineStringCell(cellRef, "", if (isZebra) 5 else 4))
                    is Int -> rowsXml.append(numericCell(cellRef, raw.toString(), if (isZebra) 7 else 6))
                    is Long -> rowsXml.append(numericCell(cellRef, raw.toString(), if (isZebra) 7 else 6))
                    is Double -> {
                        if (raw.isNaN() || raw.isInfinite()) {
                            rowsXml.append(inlineStringCell(cellRef, "—", if (isZebra) 5 else 4))
                        } else {
                            val useDecimal = c in sheet.decimalColumnIndices || (raw % 1.0 != 0.0)
                            val style = when {
                                useDecimal && isZebra -> 9
                                useDecimal -> 8
                                isZebra -> 7
                                else -> 6
                            }
                            val formatted = if (useDecimal) {
                                String.format(Locale.US, "%.2f", raw)
                            } else {
                                raw.toLong().toString()
                            }
                            rowsXml.append(numericCell(cellRef, formatted, style))
                        }
                    }
                    is Float -> {
                        val d = raw.toDouble()
                        if (d.isNaN() || d.isInfinite()) {
                            rowsXml.append(inlineStringCell(cellRef, "—", if (isZebra) 5 else 4))
                        } else {
                            val style = if (isZebra) 9 else 8
                            rowsXml.append(numericCell(cellRef, String.format(Locale.US, "%.2f", d), style))
                        }
                    }
                    else -> rowsXml.append(inlineStringCell(cellRef, raw.toString(), if (isZebra) 5 else 4))
                }
            }
            rowsXml.append("</row>")
            rowNum++
        }

        val lastDataRow = max(headerRowNum, rowNum - 1)
        val headerColEnd = colIndexToLetter(max(0, sheet.headers.size - 1))

        return buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
            // Only one sheet may be tab-selected; marking every sheet selected groups them in Excel.
            append(if (isFirstSheet) """<sheetViews><sheetView tabSelected="1" workbookViewId="0">""" else """<sheetViews><sheetView workbookViewId="0">""")
            append("""<pane ySplit="$headerRowNum" topLeftCell="A${headerRowNum + 1}" activePane="bottomLeft" state="frozen"/>""")
            append("</sheetView></sheetViews>")
            append("""<sheetFormatPr defaultRowHeight="19"/>""")
            append("<cols>")
            colWidths.forEachIndexed { idx, w ->
                val colNum = idx + 1
                append("""<col min="$colNum" max="$colNum" width="${String.format(Locale.US, "%.1f", w)}" customWidth="1"/>""")
            }
            append("</cols>")
            append("<sheetData>")
            append(rowsXml)
            append("</sheetData>")
            if (sheet.headers.isNotEmpty() && lastDataRow >= headerRowNum) {
                append("""<autoFilter ref="A$headerRowNum:$headerColEnd$lastDataRow"/>""")
            }
            if (merges.isNotEmpty()) {
                append("""<mergeCells count="${merges.size}">""")
                merges.forEach { ref -> append("""<mergeCell ref="$ref"/>""") }
                append("</mergeCells>")
            }
            append("</worksheet>")
        }
    }

    private fun inlineStringCell(ref: String, value: String, styleIndex: Int): String {
        val safe = escapeXml(value)
        return """<c r="$ref" t="inlineStr" s="$styleIndex"><is><t xml:space="preserve">$safe</t></is></c>"""
    }

    private fun numericCell(ref: String, value: String, styleIndex: Int): String {
        return """<c r="$ref" s="$styleIndex"><v>$value</v></c>"""
    }

    private fun colIndexToLetter(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun escapeXml(input: String): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder(input.length + 12)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> {
                    val code = ch.code
                    if (code == 0x9 || code == 0xA || code == 0xD || code >= 0x20) {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }
}
