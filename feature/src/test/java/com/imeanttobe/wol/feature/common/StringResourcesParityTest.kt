package com.imeanttobe.wol.feature.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class StringResourcesParityTest {
    @Test
    fun featureEnglishAndKoreanStringResourcesStayInParity() {
        val repoRoot = resolveRepoRoot()
        val defaultFile = File(repoRoot, "feature/src/main/res/values/strings.xml")
        val koreanFile = File(repoRoot, "feature/src/main/res/values-ko/strings.xml")

        assertTrue("Missing default strings.xml: ${defaultFile.path}", defaultFile.exists())
        assertTrue("Missing Korean strings.xml: ${koreanFile.path}", koreanFile.exists())

        val defaultEntries = parseStringsXml(defaultFile)
        val koreanEntries = parseStringsXml(koreanFile)

        val expectedTranslatableKeys =
            defaultEntries
                .filterValues { it.translatable }
                .keys

        assertEquals(
            "Translatable keys mismatch between ${defaultFile.path} and ${koreanFile.path}",
            expectedTranslatableKeys,
            koreanEntries.keys,
        )

        defaultEntries.forEach { (key, entry) ->
            assertFalse("Blank default value for key '$key'", entry.value.isBlank())
        }

        expectedTranslatableKeys.forEach { key ->
            val defaultValue = defaultEntries.getValue(key).value
            val koreanValue = koreanEntries.getValue(key).value
            assertFalse("Blank Korean value for key '$key'", koreanValue.isBlank())
            assertEquals(
                "Format specifiers mismatch for key '$key'",
                extractFormatSpecifiers(defaultValue),
                extractFormatSpecifiers(koreanValue),
            )
        }
    }

    @Test
    fun localizedRawDocumentResourcesStayInParityAndNonLocalizedRawFilesExist() {
        val repoRoot = resolveRepoRoot()
        val defaultRawDir = File(repoRoot, "feature/src/main/res/raw")
        val koreanRawDir = File(repoRoot, "feature/src/main/res/raw-ko")

        listOf("wol_guide.txt", "privacy_policy.txt").forEach { fileName ->
            val defaultFile = File(defaultRawDir, fileName)
            val koreanFile = File(koreanRawDir, fileName)
            assertTrue("Missing default raw file: ${defaultFile.path}", defaultFile.exists())
            assertTrue("Missing Korean raw file: ${koreanFile.path}", koreanFile.exists())
            assertFalse("Blank default raw file: ${defaultFile.path}", defaultFile.readText().isBlank())
            assertFalse("Blank Korean raw file: ${koreanFile.path}", koreanFile.readText().isBlank())
        }

        val licensesFile = File(defaultRawDir, "open_source_licenses.txt")
        assertTrue("Missing license raw file: ${licensesFile.path}", licensesFile.exists())
        assertFalse("Blank license raw file: ${licensesFile.path}", licensesFile.readText().isBlank())
    }

    private fun parseStringsXml(file: File): Map<String, StringResourceEntry> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = document.getElementsByTagName("string")
        val entries = linkedMapOf<String, StringResourceEntry>()

        for (index in 0 until nodes.length) {
            val element = nodes.item(index) as Element
            val name = element.getAttribute("name")
            val translatableAttr = element.getAttribute("translatable")
            val translatable = translatableAttr.isEmpty() || translatableAttr.equals("true", ignoreCase = true)
            entries[name] =
                StringResourceEntry(
                    value = element.textContent.trim(),
                    translatable = translatable,
                )
        }
        return entries
    }

    private fun extractFormatSpecifiers(value: String): List<String> =
        FORMAT_SPECIFIER_REGEX
            .findAll(value)
            .map { it.value }
            .sorted()
            .toList()

    private fun resolveRepoRoot(): File {
        var current: File? = File(System.getProperty("user.dir") ?: ".").canonicalFile
        while (current != null) {
            if (File(current, "settings.gradle.kts").exists()) {
                return current
            }
            current = current.parentFile
        }
        error("Could not locate repository root containing settings.gradle.kts")
    }

    private data class StringResourceEntry(
        val value: String,
        val translatable: Boolean,
    )

    private companion object {
        val FORMAT_SPECIFIER_REGEX = Regex("%(\\d+\\$)?[sd]")
    }
}
