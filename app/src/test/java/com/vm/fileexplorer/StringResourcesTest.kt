package com.vm.fileexplorer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class StringResourcesTest {

    private fun parseStrings(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val map = linkedMapOf<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as Element
            map[el.getAttribute("name")] = el.textContent.trim()
        }
        return map
    }

    @Test
    fun englishAndHindiKeysMatchAndHindiContainsDevanagari() {
        val enFile = File("src/main/res/values/strings.xml")
        val hiFile = File("src/main/res/values-hi/strings.xml")
        assertTrue("English strings.xml missing", enFile.exists())
        assertTrue("Hindi strings.xml missing", hiFile.exists())

        val enMap = parseStrings(enFile)
        val hiMap = parseStrings(hiFile)

        assertEquals("String keys mismatch between EN and HI", enMap.keys, hiMap.keys)

        val devanagariRegex = Regex("[\\u0900-\\u097F]")
        val allowedNonDevanagari = setOf("language_english", "language_hindi", "preview_chip_label", "download_filter_apk", "download_filter_pdf")

        hiMap.forEach { (key, value) ->
            assertTrue("Empty Hindi value for $key", value.isNotBlank())
            if (key !in allowedNonDevanagari) {
                assertTrue(
                    "Hindi string '$key' must contain Devanagari characters: $value",
                    devanagariRegex.containsMatchIn(value)
                )
            }
        }
    }
}
