package com.droidisland.app.tools

import org.junit.Assert.*
import org.junit.Test

class AutomationRuleStorageTest {
    private val routine = """{"id":"test","name":"Test","enabled":true,"startHour":22,"startMinute":0,"endHour":7,"endMinute":0,"brightnessPercent":20,"themeAction":"DARK","restoreBrightnessPercent":65,"restoreThemeAction":"LIGHT"}"""
    private val volume = """{"packageName":"example.synthetic","appLabel":"Synthetic","volumePercent":70,"enabled":true}"""

    @Test fun completeRuleSnapshotsDecode() {
        assertEquals("test", decodeBrightnessRoutines("[$routine]").single().id)
        assertEquals(70, decodePerAppVolumeRules("[$volume]").single().volumePercent)
        assertTrue(decodeBrightnessRoutines("[]").isEmpty())
    }

    @Test fun malformedOrPartialRoutineRejectsEntireSnapshot() {
        listOf(
            "[$routine,42]",
            "[$routine,$routine]",
            "[$routine] trailing",
            "[${routine.replace("\"enabled\":true", "\"enabled\":\"true\"")}]",
            "[${routine.replace("\"DARK\"", "\"UNKNOWN\"")}]",
            "[${routine.replace("\"startHour\":22", "\"startHour\":24")}]",
        ).forEach { raw -> assertTrue(runCatching { decodeBrightnessRoutines(raw) }.isFailure) }
    }

    @Test fun malformedOrPartialVolumeRejectsEntireSnapshot() {
        listOf(
            "[$volume,null]",
            "[$volume,$volume]",
            "[${volume.replace("\"volumePercent\":70", "\"volumePercent\":\"70\"")}]",
            "[${volume.replace("\"volumePercent\":70", "\"volumePercent\":101")}]",
            "[${volume.replace("example.synthetic", "")}]",
        ).forEach { raw -> assertTrue(runCatching { decodePerAppVolumeRules(raw) }.isFailure) }
    }

    @Test fun unavailableReadRejectsMutationUntilExplicitValidRetry() {
        var raw = "[$volume,42]"
        var writes = 0
        val storage = AutomationRuleStorage(
            read = { decodePerAppVolumeRules(raw) },
            write = { _: List<PerAppVolumeRule> -> writes++ },
        )
        assertFalse(storage.retryRead())
        assertNull(storage.rules.value)
        assertFalse(storage.update { emptyList() })
        assertEquals(0, writes)
        assertEquals("[$volume,42]", raw)
        raw = "[$volume]"
        assertTrue(storage.retryRead())
        assertEquals(1, storage.rules.value?.size)
        assertTrue(storage.update { emptyList() })
        assertEquals(1, writes)
    }

    @Test fun changedBackingSnapshotRejectsStaleMutation() {
        var raw = "[$volume]"
        var writes = 0
        val storage = AutomationRuleStorage(
            read = { decodePerAppVolumeRules(raw) },
            write = { _: List<PerAppVolumeRule> -> writes++ },
        )
        assertTrue(storage.retryRead())
        raw = "[] trailing"
        assertFalse(storage.update { emptyList() })
        assertNull(storage.rules.value)
        assertEquals(0, writes)
        assertEquals("[] trailing", raw)
    }

    private val light = """{"packageName":"example.synthetic","appLabel":"Synthetic","enabled":false,"colorArgb":4284797695,"style":"","vibration":"NONE"}"""

    @Test fun keywordSnapshotRejectsPartialOrCoerciveDecode() {
        assertEquals(listOf("alpha", "beta"), decodeSpamKeywords("""["alpha","beta"]"""))
        assertTrue(decodeSpamKeywords("[]").isEmpty())
        listOf("""["alpha",42]""", """["alpha",null]""", """["alpha"," "]""", """["alpha"] extra""", "").forEach { raw ->
            assertTrue(runCatching { decodeSpamKeywords(raw) }.isFailure)
        }
    }

    @Test fun lightingSnapshotRequiresCompleteTypedRowsAndAllowsOmittedOptionalOverrides() {
        val decoded = decodePerAppLighting("[$light]").single()
        assertFalse(decoded.enabled)
        assertNull(decoded.style)
        assertNull(decoded.durationSeconds)
        assertNull(decoded.animationSpeed)
        val overrides = light.dropLast(1) + ""","durationSeconds":3,"animationSpeed":1.5}"""
        assertEquals(3, decodePerAppLighting("[$overrides]").single().durationSeconds)
        assertEquals(1.5f, decodePerAppLighting("[$overrides]").single().animationSpeed)
        listOf(
            "[$light,42]",
            "[$light,$light]",
            "[$light] trailing",
            "[${light.replace("\"enabled\":false", "\"enabled\":\"false\"")}]",
            "[${light.replace("\"style\":\"\"", "\"style\":\"UNKNOWN\"")}]",
            "[${light.replace("\"vibration\":\"NONE\"", "\"vibration\":\"UNKNOWN\"")}]",
            "[${light.replace(",\"enabled\":false", "")}]",
            "[${overrides.replace("\"animationSpeed\":1.5", "\"animationSpeed\":8")}]",
        ).forEach { raw -> assertTrue(runCatching { decodePerAppLighting(raw) }.isFailure) }
    }

    @Test fun malformedKeywordCollectionCanOnlyBeEditedAfterExplicitSuccessfulRetry() {
        var raw = """["alpha",42]"""
        var writes = 0
        val storage = AutomationRuleStorage(
            read = { decodeSpamKeywords(raw) },
            write = { _: List<String> -> writes++ },
        )
        assertFalse(storage.retryRead())
        assertFalse(storage.update { it + "beta" })
        assertEquals(0, writes)
        raw = """["alpha"]"""
        assertTrue(storage.retryRead())
        assertEquals(listOf("alpha"), storage.rules.value)
        assertTrue(storage.update { it + "beta" })
        assertEquals(1, writes)
    }

    @Test fun staleLightingSnapshotCannotOverwriteMalformedBacking() {
        var raw = "[$light]"
        var writes = 0
        val storage = AutomationRuleStorage(
            read = { decodePerAppLighting(raw) },
            write = { _: List<PerAppLightingConfig> -> writes++ },
        )
        assertTrue(storage.retryRead())
        raw = "[$light,42]"
        assertFalse(storage.update { emptyList() })
        assertNull(storage.rules.value)
        assertEquals(0, writes)
        assertEquals("[$light,42]", raw)
    }
}
