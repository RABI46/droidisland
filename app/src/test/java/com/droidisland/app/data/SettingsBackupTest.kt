package com.droidisland.app.data

import com.droidisland.app.model.DesignLanguage
import com.droidisland.app.model.IslandSettings
import java.nio.charset.CharacterCodingException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
