package com.vm.fileexplorer

import com.vm.fileexplorer.data.local.SavedFtpServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedFtpServerTest {

    @Test
    fun roundTripsServersWithSpecialCharacters() {
        val servers = listOf(
            SavedFtpServer(
                id = "id-2",
                label = "Office | NAS",
                host = "192.168.1.50",
                port = 2121,
                username = "admin",
                password = "p@ss|word=123\n"
            ),
            SavedFtpServer(
                id = "id-1",
                label = "",
                host = "alpha.local",
                port = 21,
                username = "anonymous",
                password = ""
            )
        )

        val encoded = SavedFtpServer.encodeList(servers)
        val decoded = SavedFtpServer.decodeList(encoded)

        assertEquals(2, decoded.size)
        // Sorted by displayTitle ascending
        assertEquals("alpha.local", decoded[0].displayTitle)
        assertEquals("", decoded[0].password)
        assertEquals("Office | NAS", decoded[1].displayTitle)
        assertEquals(2121, decoded[1].port)
        assertEquals("p@ss|word=123\n", decoded[1].password)
    }

    @Test
    fun blankInputReturnsEmptyList() {
        assertTrue(SavedFtpServer.decodeList("").isEmpty())
        assertTrue(SavedFtpServer.decodeList("   ").isEmpty())
    }
}
