package com.imeanttobe.wol.feature.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WolInputEditingTest {
    @Test
    fun addsTrailingDashOnInputAndRemovesItOnDeletion() {
        assertEquals(MacInputEdit("E8-", 3, 3), editMacInput("E", "E8", 2, 2))
        assertEquals(MacInputEdit("E8", 2, 2), editMacInput("E8-3", "E8-", 3, 3))
        assertEquals(MacInputEdit("E8", 2, 2), editMacInput("E8-", "E8", 2, 2))
        assertEquals(MacInputEdit("E", 1, 1), editMacInput("E8", "E", 1, 1))
    }

    @Test
    fun acceptsExistingPasteFormatsAndRejectsExtraDigits() {
        val expected = MacInputEdit("E8-3A-BC-12-34-56", 17, 17)
        for (pasted in listOf("E83ABC123456", "E8:3A:BC:12:34:56", "E8  3A BC 12 34 56", expected.text)) {
            assertEquals(expected, editMacInput("", pasted, pasted.length, pasted.length))
        }
        assertNull(editMacInput(expected.text, expected.text + "7", 18, 18))
    }

    @Test
    fun mapsSelectionWhenReplacingDigitsOrDeletingAnInternalDash() {
        assertEquals(MacInputEdit("E8-3A-BC", 2, 2), editMacInput("E8-3A-BC", "E83A-BC", 2, 2))
        assertEquals(MacInputEdit("EA-4A-BC", 4, 4), editMacInput("E8-3A-BC", "EA4A-BC", 3, 3))
        assertEquals(MacInputEdit("E8-3A", 4, 1), editMacInput("", "E83A", 3, 1))
    }

    @Test
    fun countsAliasCodePointsAndLetsExistingLongAliasesGetShorter() {
        val limit = "A가😀".repeat(10)
        assertTrue(canEditAlias("", limit))
        assertFalse(canEditAlias(limit, limit + "a"))
        assertTrue(canEditAlias(limit + "ab", limit + "a"))
        assertFalse(canEditAlias(limit + "ab", limit + "cd"))
    }
}
