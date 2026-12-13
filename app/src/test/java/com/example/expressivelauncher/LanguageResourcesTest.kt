package com.example.expressivelauncher

import com.example.expressivelauncher.data.AppLanguage
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageResourcesTest {
    @Test
    fun languagesHaveAllLabelsAndFormatArguments() {
        val parser = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        val tokens = Regex("""%(?:\d+\$)?[sdf%]""")
        fun labels(suffix: String): Map<String, List<String>> {
            val xml = parser.parse(File("src/main/res/values$suffix/strings.xml"))
            val strings = xml.getElementsByTagName("string")
            return (0 until strings.length).associate { i ->
                val item = strings.item(i)
                val key = item.attributes.getNamedItem("name").nodeValue
                assertTrue(key, item.textContent.isNotBlank())
                key to tokens.findAll(item.textContent).map { it.value }.sorted().toList()
            }
        }
        val english = labels("")
        for (locale in AppLanguage.entries.mapNotNull { it.tag }.filter { it != "en" }) {
            val translated = labels("-$locale")
            assertEquals(locale, english.keys, translated.keys)
            english.forEach { (key, args) -> assertEquals("$locale/$key", args, translated[key]) }
        }
    }
}
