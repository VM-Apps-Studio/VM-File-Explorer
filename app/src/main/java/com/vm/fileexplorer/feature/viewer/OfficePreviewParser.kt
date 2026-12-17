package com.vm.fileexplorer.feature.viewer

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.StringReader
import java.util.zip.ZipFile

/**
 * Lightweight, zero-dependency, read-only preview parsers for:
 * - CSV / TSV tables (RFC-4180 quote-aware)
 * - DOCX documents (word/document.xml via ZipFile + XmlPullParser)
 * - XLSX spreadsheets (workbook.xml + sharedStrings.xml + sheet*.xml)
 *
 * Intentionally avoids Apache POI or heavy native libraries so APK size and
 * startup speed remain minimal. Original Office files are never modified.
 */
object OfficePreviewParser {

    const val DEFAULT_MAX_ROWS = 500
    const val DEFAULT_MAX_COLS = 40
    const val DEFAULT_MAX_DOCX_BLOCKS = 2000

    data class TableSheet(
        val name: String,
        val headers: List<String>,
        val rows: List<List<String>>,
        val truncated: Boolean
    )

    sealed interface DocxBlock {
        data class Heading(val text: String, val level: Int) : DocxBlock
        data class Paragraph(val text: String) : DocxBlock
        data class Table(val rows: List<List<String>>) : DocxBlock
    }

    data class DocxPreview(
        val blocks: List<DocxBlock>,
        val truncated: Boolean
    )

    data class XlsxPreview(
        val sheets: List<TableSheet>
    )

    /**
     * Parses CSV (`,`) or TSV (`\t`) text into a structured table.
     */
    fun parseDelimitedTable(
        text: String,
        delimiter: Char = ',',
        sheetName: String = "Table",
        maxRows: Int = DEFAULT_MAX_ROWS,
        maxCols: Int = DEFAULT_MAX_COLS
    ): TableSheet {
        val parsedRows = mutableListOf<List<String>>()
        var truncated = false
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        val n = text.length

        fun finishRow() {
            currentRow.add(cell.toString())
            cell.setLength(0)
            // Skip completely empty trailing lines
            if (currentRow.size > 1 || currentRow.firstOrNull().orEmpty().isNotEmpty()) {
                if (parsedRows.size <= maxRows) {
                    parsedRows.add(
                        if (currentRow.size > maxCols) currentRow.take(maxCols) else currentRow.toList()
                    )
                } else {
                    truncated = true
                }
            }
            currentRow.clear()
        }

        while (i < n && !truncated) {
            val ch = text[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < n && text[i + 1] == '"') {
                            cell.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        cell.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == delimiter -> {
                    currentRow.add(cell.toString())
                    cell.setLength(0)
                }
                ch == '\r' -> {
                    if (i + 1 < n && text[i + 1] == '\n') i++
                    finishRow()
                }
                ch == '\n' -> finishRow()
                else -> cell.append(ch)
            }
            i++
        }
        if (!truncated && (cell.isNotEmpty() || currentRow.isNotEmpty())) {
            finishRow()
        }

        if (parsedRows.isEmpty()) {
            return TableSheet(sheetName, emptyList(), emptyList(), false)
        }
        val headers = parsedRows.first()
        val colCount = maxOf(headers.size, parsedRows.drop(1).maxOfOrNull { it.size } ?: 0).coerceAtMost(maxCols)
        val normHeaders = headers + List((colCount - headers.size).coerceAtLeast(0)) { "" }
        val dataRows = parsedRows.drop(1).map { row ->
            row + List((colCount - row.size).coerceAtLeast(0)) { "" }
        }
        return TableSheet(sheetName, normHeaders, dataRows, truncated)
    }

    /**
     * Extracts clean headings, paragraphs, and simple tables from a `.docx` archive.
     */
    fun parseDocxPreview(
        file: File,
        maxBlocks: Int = DEFAULT_MAX_DOCX_BLOCKS
    ): DocxPreview {
        ZipFile(file).use { zip ->
            val entry = zip.getEntry("word/document.xml")
                ?: return DocxPreview(emptyList(), false)
            val xml = zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
            return parseDocxXml(xml, maxBlocks)
        }
    }

    internal fun parseDocxXml(xml: String, maxBlocks: Int = DEFAULT_MAX_DOCX_BLOCKS): DocxPreview {
        val blocks = mutableListOf<DocxBlock>()
        var truncated = false

        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var inTable = false
        var inRow = false
        var inCell = false
        var inPara = false
        var inText = false
        var headingLevel = 0

        val paraBuf = StringBuilder()
        val cellBuf = StringBuilder()
        var currentRow = mutableListOf<String>()
        var currentTable = mutableListOf<List<String>>()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && !truncated) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    val tag = localName(parser.name)
                    when (tag) {
                        "tbl" -> {
                            inTable = true
                            currentTable = mutableListOf()
                        }
                        "tr" -> if (inTable) {
                            inRow = true
                            currentRow = mutableListOf()
                        }
                        "tc" -> if (inRow) {
                            inCell = true
                            cellBuf.setLength(0)
                        }
                        "p" -> {
                            inPara = true
                            headingLevel = 0
                            paraBuf.setLength(0)
                        }
                        "pStyle" -> if (inPara && !inTable) {
                            val styleVal = parser.getAttributeValue(null, "w:val")
                                ?: parser.getAttributeValue(null, "val")
                                ?: ""
                            headingLevel = detectHeadingLevel(styleVal)
                        }
                        "t" -> inText = true
                        "tab" -> if (inPara) {
                            if (inCell) cellBuf.append("    ") else paraBuf.append("    ")
                        }
                        "br" -> if (inPara) {
                            if (inCell) cellBuf.append('\n') else paraBuf.append('\n')
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inText && inPara) {
                        val txt = parser.text.orEmpty()
                        if (inCell) cellBuf.append(txt) else paraBuf.append(txt)
                    }
                }
                XmlPullParser.END_TAG -> {
                    val tag = localName(parser.name)
                    when (tag) {
                        "t" -> inText = false
                        "p" -> {
                            if (inCell) {
                                if (cellBuf.isNotEmpty() && !cellBuf.endsWith("\n")) {
                                    cellBuf.append('\n')
                                }
                            } else if (!inTable) {
                                val line = paraBuf.toString().trim()
                                if (line.isNotEmpty()) {
                                    if (blocks.size >= maxBlocks) {
                                        truncated = true
                                    } else if (headingLevel > 0) {
                                        blocks.add(DocxBlock.Heading(line, headingLevel))
                                    } else {
                                        blocks.add(DocxBlock.Paragraph(line))
                                    }
                                }
                            }
                            inPara = false
                        }
                        "tc" -> if (inRow) {
                            currentRow.add(cellBuf.toString().trim())
                            inCell = false
                        }
                        "tr" -> if (inTable) {
                            if (currentRow.isNotEmpty()) currentTable.add(currentRow.toList())
                            inRow = false
                        }
                        "tbl" -> {
                            if (currentTable.isNotEmpty()) {
                                if (blocks.size >= maxBlocks) {
                                    truncated = true
                                } else {
                                    blocks.add(DocxBlock.Table(currentTable.toList()))
                                }
                            }
                            inTable = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        return DocxPreview(blocks, truncated)
    }

    /**
     * Parses `.xlsx` workbook metadata, shared strings, and sheet cell grids (read-only).
     */
    fun parseXlsxSheets(
        file: File,
        maxRows: Int = DEFAULT_MAX_ROWS,
        maxCols: Int = DEFAULT_MAX_COLS
    ): XlsxPreview {
        ZipFile(file).use { zip ->
            val sharedStrings = readSharedStrings(zip)
            val sheetRefs = readWorkbookSheets(zip)
            val sheets = sheetRefs.mapNotNull { (name, targetPath) ->
                val normalized = targetPath.trimStart('/')
                val entry = zip.getEntry(normalized)
                    ?: zip.getEntry("xl/$normalized")
                    ?: return@mapNotNull null
                val xml = zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
                parseWorksheetXml(xml, name, sharedStrings, maxRows, maxCols)
            }
            return XlsxPreview(sheets)
        }
    }

    private fun readSharedStrings(zip: ZipFile): List<String> {
        val entry = zip.getEntry("xl/sharedStrings.xml") ?: return emptyList()
        val xml = zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val result = mutableListOf<String>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var inSi = false
        var inT = false
        val buf = StringBuilder()
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (localName(parser.name)) {
                    "si" -> { inSi = true; buf.setLength(0) }
                    "t" -> if (inSi) inT = true
                }
                XmlPullParser.TEXT -> if (inT) buf.append(parser.text.orEmpty())
                XmlPullParser.END_TAG -> when (localName(parser.name)) {
                    "t" -> inT = false
                    "si" -> { result.add(buf.toString()); inSi = false }
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun readWorkbookSheets(zip: ZipFile): List<Pair<String, String>> {
        val relsEntry = zip.getEntry("xl/_rels/workbook.xml.rels")
        val relMap = mutableMapOf<String, String>()
        if (relsEntry != null) {
            val relsXml = zip.getInputStream(relsEntry).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
            parser.setInput(StringReader(relsXml))
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && localName(parser.name) == "Relationship") {
                    val id = parser.getAttributeValue(null, "Id")
                    val target = parser.getAttributeValue(null, "Target")
                    if (!id.isNullOrBlank() && !target.isNullOrBlank()) {
                        relMap[id] = if (target.startsWith("/")) target.trimStart('/') else "xl/${target.trimStart('/')}"
                    }
                }
                event = parser.next()
            }
        }

        val wbEntry = zip.getEntry("xl/workbook.xml") ?: return emptyList()
        val wbXml = zip.getInputStream(wbEntry).bufferedReader(Charsets.UTF_8).use { it.readText() }
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
        parser.setInput(StringReader(wbXml))
        val sheets = mutableListOf<Pair<String, String>>()
        var sheetIdx = 1
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && localName(parser.name) == "sheet") {
                val name = parser.getAttributeValue(null, "name") ?: "Sheet $sheetIdx"
                val rId = parser.getAttributeValue(null, "r:id")
                    ?: parser.getAttributeValue(null, "id")
                val target = (if (rId != null) relMap[rId] else null) ?: "xl/worksheets/sheet$sheetIdx.xml"
                sheets.add(name to target)
                sheetIdx++
            }
            event = parser.next()
        }
        return sheets
    }

    internal fun parseWorksheetXml(
        xml: String,
        sheetName: String,
        sharedStrings: List<String>,
        maxRows: Int = DEFAULT_MAX_ROWS,
        maxCols: Int = DEFAULT_MAX_COLS
    ): TableSheet {
        val rawRows = mutableListOf<Map<Int, String>>()
        var maxColSeen = 0
        var truncated = false

        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
        parser.setInput(StringReader(xml))

        var inRow = false
        var inCell = false
        var inVal = false
        var inInlineT = false
        var cellType = ""
        var cellColIdx = 0
        val valBuf = StringBuilder()
        var currentRow = mutableMapOf<Int, String>()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && !truncated) {
            when (event) {
                XmlPullParser.START_TAG -> when (localName(parser.name)) {
                    "row" -> {
                        inRow = true
                        currentRow = mutableMapOf()
                    }
                    "c" -> if (inRow) {
                        inCell = true
                        cellType = parser.getAttributeValue(null, "t").orEmpty()
                        val ref = parser.getAttributeValue(null, "r").orEmpty()
                        cellColIdx = if (ref.isNotEmpty()) excelColToIndex(ref) else currentRow.size
                        valBuf.setLength(0)
                    }
                    "v" -> if (inCell) inVal = true
                    "t" -> if (inCell && cellType == "inlineStr") inInlineT = true
                }
                XmlPullParser.TEXT -> if (inVal || inInlineT) {
                    valBuf.append(parser.text.orEmpty())
                }
                XmlPullParser.END_TAG -> when (localName(parser.name)) {
                    "v" -> inVal = false
                    "t" -> inInlineT = false
                    "c" -> if (inRow) {
                        if (cellColIdx in 0 until maxCols) {
                            val raw = valBuf.toString()
                            val display = when (cellType) {
                                "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) }.orEmpty()
                                "b" -> if (raw == "1") "TRUE" else "FALSE"
                                else -> raw
                            }
                            if (display.isNotEmpty()) {
                                currentRow[cellColIdx] = display
                                if (cellColIdx + 1 > maxColSeen) maxColSeen = cellColIdx + 1
                            }
                        }
                        inCell = false
                    }
                    "row" -> {
                        if (currentRow.isNotEmpty()) {
                            if (rawRows.size <= maxRows) {
                                rawRows.add(currentRow.toMap())
                            } else {
                                truncated = true
                            }
                        }
                        inRow = false
                    }
                }
            }
            event = parser.next()
        }

        if (rawRows.isEmpty() || maxColSeen == 0) {
            return TableSheet(sheetName, emptyList(), emptyList(), false)
        }
        val headers = (0 until maxColSeen).map { indexToExcelCol(it) }
        val gridRows = rawRows.map { rowMap ->
            (0 until maxColSeen).map { col -> rowMap[col].orEmpty() }
        }
        return TableSheet(sheetName, headers, gridRows, truncated)
    }

    internal fun excelColToIndex(ref: String): Int {
        var col = 0
        for (ch in ref) {
            if (ch in 'A'..'Z') col = col * 26 + (ch - 'A' + 1)
            else if (ch in 'a'..'z') col = col * 26 + (ch - 'a' + 1)
            else break
        }
        return (col - 1).coerceAtLeast(0)
    }

    internal fun indexToExcelCol(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            n--
            sb.append(('A'.code + (n % 26)).toChar())
            n /= 26
        }
        return sb.reverse().toString()
    }

    private fun localName(raw: String): String {
        val idx = raw.indexOf(':')
        return if (idx >= 0) raw.substring(idx + 1) else raw
    }

    private fun detectHeadingLevel(style: String): Int {
        val lower = style.lowercase()
        return when {
            lower == "title" -> 1
            lower.startsWith("heading") -> lower.removePrefix("heading").trim().toIntOrNull()?.coerceIn(1, 3) ?: 2
            else -> 0
        }
    }
}
