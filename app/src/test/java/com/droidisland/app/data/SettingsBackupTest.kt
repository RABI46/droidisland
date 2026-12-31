package com.droidisland.app.data

import com.droidisland.app.model.DesignLanguage
import com.droidisland.app.model.DroidbarEdgeSide
import com.droidisland.app.model.DroidbarLayoutMode
import com.droidisland.app.model.CutoutMode
import com.droidisland.app.model.IslandSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.CharacterCodingException

class SettingsBackupTest {
    private val original =
        IslandSettings(
            widthDp = 202,
            designLanguage = DesignLanguage.GLASS,
            glassOpacity = 72,
            droidbarEdgeSide = DroidbarEdgeSide.LEFT,
            droidbarLayoutMode = DroidbarLayoutMode.GRID_3,
            droidbarThreeColumnGridEnabled = true,
            droidbarBackgroundOpacity = 0.62f,
            droidbarYOffsetDp = -20,
        )
    private val content = SettingsBackup.capture(original).encode()

    @Test
    fun everyCutoutModeRoundTripsThroughBothBackupFormats() {
        for (mode in CutoutMode.entries) {
            val settings = original.copy(cutoutMode = mode)
            val backup = SettingsBackup.capture(settings)
            assertEquals(mode == CutoutMode.LEFT, backup.isLeftCutout)
            assertEquals(mode == CutoutMode.RIGHT, backup.isRightCutout)
            assertEquals(mode == CutoutMode.TEARDROP, backup.isTeardropCutout)
            assertEquals(settings, SettingsBackup.decode(backup.encode()).applyTo(IslandSettings()))
            assertEquals(settings, SettingsBackup.decode(SettingsBackup.captureJson(settings).encodeJson()).applyTo(IslandSettings()))
        }
    }

    @Test
    fun conflictingCutoutFlagsRemainInvalidInBothBackupFormats() {
        val settings = original.copy(cutoutMode = CutoutMode.LEFT)
        val legacy = SettingsBackup.capture(settings).encode()
        val json = SettingsBackup.captureJson(settings).encodeJson()
        assertThrows(IllegalArgumentException::class.java) {
            SettingsBackup.decode(legacy.replace("isRightCutout=false", "isRightCutout=true"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            SettingsBackup.decode(json.replace("\"isTeardropCutout\": false", "\"isTeardropCutout\": true"))
        }
    }

    @Test
    fun roundTripThroughFileRestoresAllowlistedSettings() {
        val backup = content.byteInputStream().use { SettingsBackup.read(it) }
        assertEquals(original, backup.applyTo(IslandSettings()))
        assertEquals(content, backup.encode())
    }

    @Test
    fun jsonRoundTripAndLegacyImport() {
        val snapshot = SettingsBackup.captureJson(original)
        val json = snapshot.encodeJson()
        assertTrue(json.contains("\"version\": 2"))
        assertTrue(json.contains("\"widthDp\": 202"))
        assertTrue(json.contains("\"designLanguage\": \"GLASS\""))
        assertEquals(snapshot, SettingsBackup.read(json.byteInputStream()))
        assertEquals(original, SettingsBackup.decode(content).applyTo(IslandSettings()))
        assertEquals(snapshot, SettingsBackup.decode("  \n$json  "))
        val current = original.copy(isEnabled = false, weatherCity = "Private")
        assertFalse(SettingsBackup.captureJson(current).encodeJson().contains("Private"))
        assertEquals(current, SettingsBackup.decode(json).applyTo(current))
    }

    @Test
    fun bothWireFormatsShareOrderedPortableFieldsAndKeepTheirOwnPrimitiveSyntax() {
        val backup = SettingsBackup.captureJson(original)
        val legacy = backup.encode().lineSequence().drop(2).filter { it.isNotEmpty() }.toList()
        val json = backup.encodeJson().lineSequence().drop(3).take(legacy.size).map {
            it.trim().removeSuffix(",")
        }.toList()
        val stringFields = setOf("designLanguage", "droidbarEdgeSide", "droidbarLayoutMode", "droidbarElementShape")
        val expected = legacy.map { line ->
            val key = line.substringBefore('=')
            val value = line.substringAfter('=')
            "\"$key\": " + if (key in stringFields) "\"$value\"" else value
        }
        assertEquals(28, legacy.size)
        assertEquals(expected, json)
        assertEquals(
            listOf("expandDamping", "expandStiffness", "appearDamping", "appearStiffness", "splitDamping", "splitStiffness"),
            backup.encodeJson().lineSequence().drop(3 + legacy.size).take(6).map {
                it.trim().substringBefore(':').trim('"')
            }.toList(),
        )
    }

    @Test
    fun reorderedWireFieldsDecodeCanonicallyWithoutAcceptingCrossVersionExtras() {
        val snapshot = SettingsBackup.captureJson(original)
        val legacy = snapshot.encode()
        val legacyFields = legacy.lineSequence().drop(2).filter { it.isNotEmpty() }.toList()
        val reorderedLegacy = "format=droidisland-settings\nversion=1\n" +
            legacyFields.reversed().joinToString("\n", postfix = "\n")
        assertEquals(legacy, SettingsBackup.decode(reorderedLegacy).encode())

        val json = snapshot.encodeJson()
        val jsonFields = json.trim().lines().drop(1).dropLast(1).map { it.trim().removeSuffix(",") }
        val reorderedJson = jsonFields.reversed().joinToString(",\n", "{\n", "\n}")
        assertEquals(snapshot, SettingsBackup.decode(reorderedJson))
        assertEquals(json, SettingsBackup.decode(reorderedJson).encodeJson())

        assertThrows(IllegalArgumentException::class.java) {
            SettingsBackup.decode(legacy + "expandDamping=0.8\n")
        }
        assertThrows(IllegalArgumentException::class.java) {
            SettingsBackup.decode(json.lines().filterNot { it.contains("\"expandDamping\":") }.joinToString("\n"))
        }
    }

    @Test
    fun jsonRestoresCurvesButLegacyKeepsCurrentCurves() {
        val custom =
            original.copy(
                expandDamping = 0.9f,
                expandStiffness = 600f,
                appearDamping = 0.8f,
                appearStiffness = 450f,
                splitDamping = 0.7f,
                splitStiffness = 500f,
            )
        val json = SettingsBackup.captureJson(custom).encodeJson()
        assertEquals(custom, SettingsBackup.decode(json).applyTo(original))
        assertEquals(custom, SettingsBackup.decode(content).applyTo(custom))
        assertThrows(IllegalArgumentException::class.java) {
            SettingsBackup.decode(json.replace("\"expandDamping\": 0.9", "\"expandDamping\": 100"))
        }
    }

    @Test
    fun jsonRejectsSchemaViolationsAndMalformedDocuments() {
        val json = SettingsBackup.captureJson(original).encodeJson()
        listOf(
            json.replace("\"version\": 2", "\"version\": 99"),
            json.replace("\"widthDp\": 202", "\"widthDp\": \"202\""),
            json.replace("\"widthDp\": 202", "\"widthDp\": 0202"),
            json.replace("\"widthDp\": 202", "\"widthDp\": 9999"),
            json.replace("\"outlineColorArgb\": 872415231", "\"outlineColorArgb\": 4294967296"),
            json.replace("\"outlineColorArgb\": 872415231", "\"outlineColorArgb\": -1"),
            json.replace("\"outlineColorArgb\": 872415231", "\"outlineColorArgb\": \"872415231\""),
            json.replace("\"outlineColorArgb\": 872415231,", ""),
            json.replace("\"glassEnabled\": true", "\"glassEnabled\": \"true\""),
            json.replace("\"designLanguage\": \"GLASS\"", "\"designLanguage\": \"UNKNOWN\""),
            json.replace("\"widthDp\": 202,", ""),
            json.replace("\"widthDp\": 202", "\"widthDp\": 202, \"widthDp\": 203"),
            json.replace("\"widthDp\": 202", "\"widthDp\": 202, \"weatherCity\": \"Private\""),
            json.replace("\"widthDp\": 202", "\"widthDp\": [202]"),
            json.replace("\"widthDp\": 202", "\"widthDp\": null"),
            json.trimEnd().dropLast(1) + ",}",
            json + "{}",
            " ".repeat(SettingsBackup.MAX_BYTES) + json,
        ).forEach { invalid ->
            assertNotEquals("Test fixture must actually alter the JSON", json, invalid)
            assertThrows(IllegalArgumentException::class.java) {
                SettingsBackup.decode(invalid)
            }
        }
    }

    @Test
    fun legacyConflictingGlassFlagDoesNotOverrideExplicitDesign() {
        val old = SettingsBackup.capture(original).copy(glassEnabled = false)
        val restored = SettingsBackup.decode(old.encode()).applyTo(IslandSettings())
        assertEquals(DesignLanguage.GLASS, restored.designLanguage)
        assertTrue(SettingsBackup.capture(restored).glassEnabled)
    }

    @Test
    fun roundTripsEveryDesignLanguage() {
        DesignLanguage.entries.forEach { language ->
            val snapshot = SettingsBackup.capture(original.copy(designLanguage = language))
            assertEquals(snapshot, SettingsBackup.decode(snapshot.encode()))
        }
    }

    @Test
    fun preservesPrivateAndActivationSettings() {
        val current =
            IslandSettings(
                isEnabled = false,
                droidbarEnabled = true,
                showNotifications = true,
                showMediaLyrics = true,
                showClipboard = false,
                weatherCity = "Private city",
                blockedPackages = setOf("private.package"),
                droidbarCustomApps = listOf("private.app"),
                droidbarShortcutIds = listOf("private-shortcut"),
            )
        val encoded = SettingsBackup.capture(current).encode()
        assertFalse(encoded.contains("private", ignoreCase = true))
        assertFalse(encoded.contains("showNotifications"))
        assertFalse(encoded.contains("showMediaLyrics"))
        assertEquals(
            original.copy(
                isEnabled = current.isEnabled,
                droidbarEnabled = current.droidbarEnabled,
                showNotifications = current.showNotifications,
                showMediaLyrics = current.showMediaLyrics,
                showClipboard = current.showClipboard,
                weatherCity = current.weatherCity,
                blockedPackages = current.blockedPackages,
                droidbarCustomApps = current.droidbarCustomApps,
                droidbarShortcutIds = current.droidbarShortcutIds,
            ),
            SettingsBackup.decode(content).applyTo(current),
        )
    }

    @Test
    fun rejectsWrongTypeInvalidRangeAndInconsistentLayout() {
        val replacements =
            listOf(
                "widthDp=202" to "widthDp=not-a-number",
                "widthDp=202" to "widthDp=9999",
                "outlineColorArgb=872415231" to "outlineColorArgb=4294967296",
                "outlineColorArgb=872415231" to "outlineColorArgb=-1",
                "outlineColorArgb=872415231" to "outlineColorArgb=not-a-number",
                "droidbarThreeColumnGridEnabled=true" to "droidbarThreeColumnGridEnabled=1",
                "droidbarThreeColumnGridEnabled=true" to "droidbarThreeColumnGridEnabled=false",
                "droidbarBackgroundOpacity=0.62" to "droidbarBackgroundOpacity=NaN",
                "droidbarBackgroundOpacity=0.62" to "droidbarBackgroundOpacity=Infinity",
                "designLanguage=GLASS" to "designLanguage=UNKNOWN",
                "droidbarEdgeSide=LEFT" to "droidbarEdgeSide=TOP",
            )
        replacements.forEach { (valid, invalid) ->
            assertThrows(IllegalArgumentException::class.java) {
                SettingsBackup.decode(content.replace(valid, invalid))
            }
        }
    }

    @Test
    fun rejectsUnknownVersionMissingDuplicateAndUnexpectedKeys() {
        val invalidBackups =
            listOf(
                content.replace("version=1", "version=2"),
                content.replace("widthDp=202\n", ""),
                content.replace("outlineColorArgb=872415231\n", ""),
                content + "widthDp=205",
                content + "weatherCity=Private",
            )
        invalidBackups.forEach { input ->
            assertThrows(IllegalArgumentException::class.java) { SettingsBackup.decode(input) }
        }
    }

    @Test
    fun rejectsOversizedAndMalformedUtf8Files() {
        assertThrows(IllegalArgumentException::class.java) {
            SettingsBackup.read(ByteArray(SettingsBackup.MAX_BYTES + 1).inputStream())
        }
        assertThrows(CharacterCodingException::class.java) {
            SettingsBackup.read(byteArrayOf(0xC3.toByte(), 0x28).inputStream())
        }
    }

    @Test
    fun legacyOutlineColorIsAcceptedButNotRetainedByV1OrV2BackupModels() {
        val settings = original.copy(showOutline = false, outlineThicknessDp = 2.75f)
        val v1 = SettingsBackup.capture(settings)
        val v2 = SettingsBackup.captureJson(settings)
        val canonicalColor = 0x33FFFFFFL
        val historicalColor = 0xff102030L
        val oldV1 = v1.encode().replace("outlineColorArgb=$canonicalColor", "outlineColorArgb=$historicalColor")
        val oldV2 = v2.encodeJson().replace("\"outlineColorArgb\": $canonicalColor", "\"outlineColorArgb\": $historicalColor")
        assertNotEquals(v1.encode(), oldV1)
        assertNotEquals(v2.encodeJson(), oldV2)

        val decodedV1 = SettingsBackup.decode(oldV1)
        val decodedV2 = SettingsBackup.decode(oldV2)
        // The wire-only color does not affect equality, re-export, or the real outline settings.
        assertEquals(v1, decodedV1)
        assertEquals(v2, decodedV2)
        assertEquals(settings, decodedV1.applyTo(IslandSettings()))
        assertEquals(settings, decodedV2.applyTo(IslandSettings()))
        assertEquals(v1.encode(), decodedV1.encode())
        assertEquals(v2.encodeJson(), decodedV2.encodeJson())
        assertTrue(decodedV1.encode().contains("outlineColorArgb=$canonicalColor"))
        assertTrue(decodedV2.encodeJson().contains("\"outlineColorArgb\": $canonicalColor"))
    }
}
