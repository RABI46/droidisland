package com.droidisland.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Keeps every translation file in sync with the default English resources.
 *
 * The test reads the XML directly (no Android runtime needed) so it runs as a
 * plain JVM test and fails the build as soon as a string, plural or format
 * placeholder drifts between locales.
 */
class I18nParityTest {
    private data class Entry(
        val values: List<String>,
        val quantities: Set<String>?,
    )

    private val defaultLocale = "values"

    private fun resDir(): File {
        val candidates = listOf(File("src/main/res"), File("app/src/main/res"))
        return candidates.firstOrNull { it.isDirectory }
            ?: error("res directory not found from ${File(".").absolutePath}")
    }

    private fun localeDirs(): List<File> =
        resDir()
            .listFiles { file -> file.isDirectory && file.name.startsWith("values") }
            ?.filter { File(it, "strings.xml").isFile }
            ?.sortedBy { it.name }
            ?: emptyList()

    private fun read(file: File): Map<String, Entry> {
        val document =
            DocumentBuilderFactory
                .newInstance()
                .newDocumentBuilder()
                .parse(file)
        val root = document.documentElement
        val entries = linkedMapOf<String, Entry>()

        val strings = root.getElementsByTagName("string")
        for (index in 0 until strings.length) {
            val element = strings.item(index) as Element
            entries[element.getAttribute("name")] = Entry(listOf(element.textContent.trim()), null)
        }

        val plurals = root.getElementsByTagName("plurals")
        for (index in 0 until plurals.length) {
            val element = plurals.item(index) as Element
            val items = element.getElementsByTagName("item")
            val values = mutableListOf<String>()
            val quantities = linkedSetOf<String>()
            for (itemIndex in 0 until items.length) {
                val item = items.item(itemIndex) as Element
                quantities += item.getAttribute("quantity")
                values += item.textContent.trim()
            }
            entries[element.getAttribute("name")] = Entry(values, quantities)
        }
        return entries
    }

    private fun placeholders(entry: Entry): Set<String> {
        val pattern = Regex("""%(\d+)\$[a-zA-Z]""")
        return entry.values
            .flatMap { value ->
                pattern.findAll(value).map { it.groupValues[0] }.toList()
            }.toSet()
    }

    @Test
    fun everyLocaleHasTheSameKeysAsEnglish() {
        val base = read(File(resDir(), "$defaultLocale/strings.xml"))
        assertTrue("default strings are empty", base.isNotEmpty())

        for (locale in localeDirs().filter { it.name != defaultLocale }) {
            val translated = read(File(locale, "strings.xml"))
            val missing = (base.keys - translated.keys).sorted()
            val extra = (translated.keys - base.keys).sorted()
            assertEquals("${locale.name}: missing translations $missing", emptyList<String>(), missing)
            assertEquals("${locale.name}: keys not present in English $extra", emptyList<String>(), extra)
        }
    }

    @Test
    fun placeholdersAreIdenticalInEveryLocale() {
        val base = read(File(resDir(), "$defaultLocale/strings.xml"))
        for (locale in localeDirs().filter { it.name != defaultLocale }) {
            val translated = read(File(locale, "strings.xml"))
            for ((key, entry) in base) {
                val other = translated[key] ?: continue
                assertEquals(
                    "${locale.name}/$key has different format placeholders",
                    placeholders(entry),
                    placeholders(other),
                )
            }
        }
    }

    @Test
    fun pluralsDeclareOneAndOther() {
        for (locale in localeDirs()) {
            val entries = read(File(locale, "strings.xml"))
            for ((key, entry) in entries) {
                val quantities = entry.quantities ?: continue
                assertTrue(
                    "${locale.name}/$key is missing the 'one' plural form",
                    quantities.contains("one"),
                )
                assertTrue(
                    "${locale.name}/$key is missing the 'other' plural form",
                    quantities.contains("other"),
                )
            }
        }
    }

    @Test
    fun everyConfiguredLocaleHasAResourceDirectory() {
        val config = File(resDir(), "xml/locales_config.xml")
        assertTrue("locales_config.xml is missing", config.isFile)

        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(config)
        val locales = document.getElementsByTagName("locale")
        assertTrue("no locale declared", locales.length > 0)

        val available = localeDirs().map { it.name }.toSet()
        for (index in 0 until locales.length) {
            val tag = (locales.item(index) as Element).getAttribute("android:name")
            if (tag.isBlank() || tag == "en") continue
            val parts = tag.split("-")
            val qualifier =
                if (parts.size == 2 && parts[1].length == 2) {
                    "values-${parts[0]}-r${parts[1].uppercase()}"
                } else {
                    "values-$tag"
                }
            assertTrue(
                "locales_config declares $tag but $qualifier is missing",
                available.contains(qualifier),
            )
        }
    }
}
