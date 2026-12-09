package com.example.notifier

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.*
import org.junit.Test
import org.w3c.dom.Element

class LocalizationTest {
    private fun strings(folder: String): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/$folder/strings.xml"))
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).associate { index ->
            val element = nodes.item(index) as Element
            element.getAttribute("name") to element.textContent
        }
    }

    @Test fun bothLanguagesHaveCompleteMatchingFormatArguments() {
        val en = strings("values")
        val ru = strings("values-ru")
        assertEquals(en.keys, ru.keys)
        val placeholders = Regex("%[1-9][0-9]*\\\$[sd]")
        for (key in en.keys) {
            assertTrue("Empty English translation: $key", en.getValue(key).isNotBlank())
            assertTrue("Empty Russian translation: $key", ru.getValue(key).isNotBlank())
            assertEquals("Format arguments differ: $key",
                placeholders.findAll(en.getValue(key)).map { it.value }.toList(),
                placeholders.findAll(ru.getValue(key)).map { it.value }.toList())
        }
    }

    @Test fun presetsAndLegacyDiagnosticsHaveTranslationsInBothLanguages() {
        // Resource identifiers for presets are compiled; persisted results use stable symbolic codes.
        for (folder in listOf("values", "values-ru")) {
            val text = strings(folder)
            for (code in legacyMessages.values) assertTrue("Missing $code in $folder", code in text)
            for (name in listOf("short", "double", "triple", "noticeable", "long", "original")) {
                assertTrue("Missing preset: $name", "preset_$name" in text)
            }
        }
    }
}
