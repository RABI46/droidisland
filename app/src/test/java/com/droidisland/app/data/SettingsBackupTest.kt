package com.droidisland.app.data

import com.droidisland.app.model.DesignLanguage
import com.droidisland.app.model.IslandSettings
import java.nio.charset.CharacterCodingException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class SettingsBackupTest {
    private val original = IslandSettings(
        widthDp = 202,
        designLanguage = DesignLanguage.GLASS,
        glassOpacity = 72,
        outlineColorArgb = 0xFF102030,
        droidbarEdgeSide = "LEFT",
        droidbarLayoutMode = "GRID_3",
        droidbarThreeColumnGridEnabled = true,
        droidbarBackgroundOpacity = 0.62f,
        droidbarYOffsetDp = -20,
    )
    private val content = SettingsBackup.capture(original).encode()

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
    fun jsonRestoresCurvesButLegacyKeepsCurrentCurves() {
        val custom = original.copy(expandDamping = 0.9f, expandStiffness = 600f,
            appearDamping = 0.8f, appearStiffness = 450f, splitDamping = 0.7f, splitStiffness = 500f)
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
            json.replace("\"glassEnabled\": false", "\"glassEnabled\": \"false\""),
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
            assertThrows(IllegalArgumentException::class.java) {
                SettingsBackup.decode(invalid)
            }
        }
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
        val current = IslandSettings(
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
        val replacements = listOf(
            "widthDp=202" to "widthDp=not-a-number",
            "widthDp=202" to "widthDp=9999",
            "outlineColorArgb=${original.outlineColorArgb}" to "outlineColorArgb=4294967296",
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
        val invalidBackups = listOf(
            content.replace("version=1", "version=2"),
            content.replace("widthDp=202\n", ""),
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
}
