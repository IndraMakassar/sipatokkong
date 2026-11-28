package com.antoniusindra.sipatokkong.core.export

import java.io.BufferedOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Lightweight, zero-dependency OpenXML `.xlsx` workbook writer.
 *
 * Produces a standards-compliant Excel 2007+ workbook (`.xlsx`) that opens cleanly without format
 * warnings in Microsoft Excel, Google Sheets, WPS Office, and LibreOffice, complete with:
 * - Sipatokkong teal (`#2E6E7E`) bold white header row (`s="1"`)
 * - Bold section/summary key cells (`s="2"`)
 * - Thin cell borders & top-aligned text wrapping (`s="3"`)
 * - Frozen header row (`ySplit="1"`) and auto-fitted column widths
 */
object ExcelWorkbookWriter {

    sealed interface Cell {
        data class Text(val value: String, val bold: Boolean = false) : Cell
        data class Number(val value: Double, val bold: Boolean = false) : Cell

        companion object {
            fun of(raw: String?, bold: Boolean = false): Cell = Text(raw.orEmpty(), bold)
            fun num(raw: Int, bold: Boolean = false): Cell = Number(raw.toDouble(), bold)
            fun num(raw: Long, bold: Boolean = false): Cell = Number(raw.toDouble(), bold)
        }
    }

    data class Sheet(
        val name: String,
        val headers: List<String>,
        val rows: List<List<Cell>>,
    )

    fun write(output: OutputStream, sheets: List<Sheet>) {
        require(sheets.isNotEmpty()) { "Workbook requires at least one sheet." }
        val sanitized = sheets.mapIndexed { idx, s ->
            val safeName = sanitizeSheetName(s.name, idx + 1)
            s.copy(name = safeName)
        }

        ZipOutputStream(BufferedOutputStream(output)).use { zip ->
            putXml(zip, "[Content_Types].xml", buildContentTypesXml(sanitized.size))
            putXml(zip, "_rels/.rels", buildRootRelsXml())
            putXml(zip, "xl/workbook.xml", buildWorkbookXml(sanitized))
            putXml(zip, "xl/_rels/workbook.xml.rels", buildWorkbookRelsXml(sanitized.size))
            putXml(zip, "xl/styles.xml", buildStylesXml())

            sanitized.forEachIndexed { index, sheet ->
                putXml(zip, "xl/worksheets/sheet${index + 1}.xml", buildWorksheetXml(sheet))
            }
            zip.finish()
        }
    }

    private fun putXml(zip: ZipOutputStream, entryName: String, xml: String) {
        zip.putNextEntry(ZipEntry(entryName))
        zip.write(xml.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    internal fun sanitizeSheetName(raw: String, fallbackIndex: Int): String {
        val cleaned = raw
            .replace(Regex("[\\\\/?*\\[\\]:]"), " ")
            .trim()
            .take(31)
            .trim()
        return cleaned.ifEmpty { "Sheet$fallbackIndex" }
    }

    internal fun columnRef(zeroBasedCol: Int): String {
        var n = zeroBasedCol
        val sb = StringBuilder()
        while (n >= 0) {
            sb.insert(0, ('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.toString()
    }

    internal fun escapeXml(raw: String): String = buildString(raw.length + 16) {
        for (ch in raw) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                '\t', '\n', '\r' -> append(ch)
                else -> if (ch.code >= 0x20) append(ch)
            }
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
        append("""</Types>""")
    }

    private fun buildRootRelsXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
            """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>""" +
            """</Relationships>"""

    private fun buildWorkbookXml(sheets: List<Sheet>): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        append("""<sheets>""")
        sheets.forEachIndexed { idx, sheet ->
            val id = idx + 1
            append("""<sheet name="${escapeXml(sheet.name)}" sheetId="$id" r:id="rId$id"/>""")
        }
        append("""</sheets>""")
        append("""</workbook>""")
    }

    private fun buildWorkbookRelsXml(sheetCount: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
        for (i in 1..sheetCount) {
            append("""<Relationship Id="rId$i" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet$i.xml"/>""")
        }
        append("""<Relationship Id="rId${sheetCount + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
        append("""</Relationships>""")
    }

    /**
     * Style indices (`cellXfs`):
     * - `0`: Default cell
     * - `1`: Header cell (Sipatokkong BrandTeal `#2E6E7E` fill, white bold 11pt, thin border)
     * - `2`: Bold data cell with thin border
     * - `3`: Regular data cell with thin border & wrapText
     */
    private fun buildStylesXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""" +
            """<fonts count="3">""" +
            """<font><sz val="11"/><name val="Calibri"/></font>""" +
            """<font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>""" +
            """<font><b/><sz val="11"/><color rgb="FF1E4C57"/><name val="Calibri"/></font>""" +
            """</fonts>""" +
            """<fills count="3">""" +
            """<fill><patternFill patternType="none"/></fill>""" +
            """<fill><patternFill patternType="gray125"/></fill>""" +
            """<fill><patternFill patternType="solid"><fgColor rgb="FF2E6E7E"/><bgColor indexed="64"/></patternFill></fill>""" +
            """</fills>""" +
            """<borders count="2">""" +
            """<border><left/><right/><top/><bottom/><diagonal/></border>""" +
            """<border>""" +
            """<left style="thin"><color rgb="FFD0D7DE"/></left>""" +
            """<right style="thin"><color rgb="FFD0D7DE"/></right>""" +
            """<top style="thin"><color rgb="FFD0D7DE"/></top>""" +
            """<bottom style="thin"><color rgb="FFD0D7DE"/></bottom>""" +
            """<diagonal/>""" +
            """</border>""" +
            """</borders>""" +
            """<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
            """<cellXfs count="4">""" +
            """<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>""" +
            """<xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>""" +
            """<xf numFmtId="0" fontId="2" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment vertical="top" wrapText="1"/></xf>""" +
            """<xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment vertical="top" wrapText="1"/></xf>""" +
            """</cellXfs>""" +
            """</styleSheet>"""

    private fun buildWorksheetXml(sheet: Sheet): String {
        val colCount = maxOf(
            sheet.headers.size,
            sheet.rows.maxOfOrNull { it.size } ?: 0,
            1,
        )
        val widths = IntArray(colCount) { col ->
            val headerLen = sheet.headers.getOrNull(col)?.length ?: 10
            var maxCellLen = headerLen
            for (row in sheet.rows) {
                val cellLen = when (val c = row.getOrNull(col)) {
                    is Cell.Text -> c.value.lineSequence().maxOfOrNull { it.length } ?: 0
                    is Cell.Number -> 12
                    null -> 0
                }
                if (cellLen > maxCellLen) maxCellLen = cellLen
            }
            (maxCellLen + 4).coerceIn(12, 46)
        }

        return buildString(4096) {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
            append("""<sheetViews><sheetView workbookViewId="0">""")
            append("""<pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/>""")
            append("""</sheetView></sheetViews>""")

            append("""<cols>""")
            for (c in 0 until colCount) {
                val idx = c + 1
                append("""<col min="$idx" max="$idx" width="${widths[c]}" customWidth="1"/>""")
            }
            append("""</cols>""")

            append("""<sheetData>""")
            // Row 1: Headers
            append("""<row r="1" ht="24" customHeight="1">""")
            sheet.headers.forEachIndexed { colIdx, title ->
                val ref = "${columnRef(colIdx)}1"
                append("""<c r="$ref" t="inlineStr" s="1"><is><t xml:space="preserve">${escapeXml(title)}</t></is></c>""")
            }
            append("""</row>""")

            // Data rows
            sheet.rows.forEachIndexed { rowOffset, cells ->
                val rowNum = rowOffset + 2
                append("""<row r="$rowNum">""")
                cells.forEachIndexed { colIdx, cell ->
                    val ref = "${columnRef(colIdx)}$rowNum"
                    when (cell) {
                        is Cell.Text -> {
                            val style = if (cell.bold) 2 else 3
                            append("""<c r="$ref" t="inlineStr" s="$style"><is><t xml:space="preserve">${escapeXml(cell.value)}</t></is></c>""")
                        }
                        is Cell.Number -> {
                            val style = if (cell.bold) 2 else 3
                            val formatted = if (cell.value % 1.0 == 0.0) {
                                cell.value.toLong().toString()
                            } else {
                                cell.value.toString()
                            }
                            append("""<c r="$ref" s="$style"><v>$formatted</v></c>""")
                        }
                    }
                }
                append("""</row>""")
            }
            append("""</sheetData>""")
            append("""</worksheet>""")
        }
    }
}
