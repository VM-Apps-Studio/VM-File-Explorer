package com.vm.fileexplorer.feature.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfficePreviewParserTest {

    @Test
    fun parseCsv_handlesQuotesAndEmbeddedCommas() {
        val csv = listOf(
            "Name,City,Note",
            "\"Aarav, K.\",Lucknow,\"Said \"\"Hello\"\"\"",
            "Meera,Kanpur,Simple"
        ).joinToString("\n")

        val table = OfficePreviewParser.parseDelimitedTable(csv, delimiter = ',')
        assertEquals(listOf("Name", "City", "Note"), table.headers)
        assertEquals(2, table.rows.size)
        assertEquals("Aarav, K.", table.rows[0][0])
        assertEquals("Said \"Hello\"", table.rows[0][2])
        assertEquals("Kanpur", table.rows[1][1])
        assertFalse(table.truncated)
    }

    @Test
    fun parseTsv_andTruncation() {
        val lines = buildString {
            appendLine("ColA\tColB")
            repeat(5) { appendLine("v$it\tw$it") }
        }
        val table = OfficePreviewParser.parseDelimitedTable(lines, delimiter = '\t', maxRows = 3)
        assertEquals(listOf("ColA", "ColB"), table.headers)
        assertEquals(3, table.rows.size)
        assertTrue(table.truncated)
    }

    @Test
    fun excelColumnConversion_roundTrip() {
        assertEquals(0, OfficePreviewParser.excelColToIndex("A1"))
        assertEquals(2, OfficePreviewParser.excelColToIndex("C12"))
        assertEquals(26, OfficePreviewParser.excelColToIndex("AA5"))
        assertEquals("A", OfficePreviewParser.indexToExcelCol(0))
        assertEquals("Z", OfficePreviewParser.indexToExcelCol(25))
        assertEquals("AA", OfficePreviewParser.indexToExcelCol(26))
    }
}
