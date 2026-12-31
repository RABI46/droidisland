package com.droidisland.app.theme;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.droidisland.app.theme.AppAppearancePolicy.*;

public class AppAppearancePolicyTest {
    @Test public void invalidStoredValuesRestoreSystemLagoon() {
        assertEquals(Mode.SYSTEM, decodeMode(null));
        assertEquals(Mode.SYSTEM, decodeMode("legacy-invalid"));
        assertEquals(Accent.LAGOON, decodeAccent(null));
        assertEquals(Accent.LAGOON, decodeAccent("unknown"));
    }

    @Test public void selectableModesRoundTripWithoutChangingIds() {
        for (Mode mode : Mode.values()) assertEquals(mode, decodeMode(mode.name()));
        for (Accent accent : Accent.values()) assertEquals(accent, decodeAccent(accent.name()));
    }

    @Test public void systemModeFollowsLightAndDarkWithTheSelectedAccent() {
        assertEquals(Palette.LAGOON_LIGHT, resolve(Mode.SYSTEM, Accent.LAGOON, false));
        assertEquals(Palette.LAGOON_AMOLED, resolve(Mode.SYSTEM, Accent.LAGOON, true));
        assertEquals(Palette.BLUE_LIGHT, resolve(Mode.SYSTEM, Accent.BLUE, false));
        assertEquals(Palette.BLUE_AMOLED, resolve(Mode.SYSTEM, Accent.BLUE, true));
    }

    @Test public void explicitLightAndAmoledOverrideSystemTheme() {
        assertEquals(Palette.BLUE_LIGHT, resolve(Mode.LIGHT, Accent.BLUE, true));
        assertEquals(Palette.LAGOON_AMOLED, resolve(Mode.AMOLED, Accent.LAGOON, false));
    }

    @Test public void classicPaletteRemainsAvailableInBothSystemModes() {
        assertEquals(Palette.PORCELAIN_LIGHT, resolve(Mode.PORCELAIN, Accent.BLUE, false));
        assertEquals(Palette.PORCELAIN_DARK, resolve(Mode.PORCELAIN, Accent.LAGOON, true));
    }

    @Test public void harmonyIsAnExplicitNeutralLightModeRegardlessOfSystemOrAccent() {
        assertEquals(Mode.HARMONY, decodeMode("HARMONY"));
        for (Accent accent : Accent.values()) {
            assertEquals(Palette.HARMONY_LIGHT, resolve(Mode.HARMONY, accent, false));
            assertEquals(Palette.HARMONY_LIGHT, resolve(Mode.HARMONY, accent, true));
        }
        assertFalse(isDark(Palette.HARMONY_LIGHT));
    }

    @Test public void darkFlagMatchesEveryResolvedPalette() {
        assertFalse(isDark(Palette.LAGOON_LIGHT));
        assertFalse(isDark(Palette.BLUE_LIGHT));
        assertFalse(isDark(Palette.PORCELAIN_LIGHT));
        assertTrue(isDark(Palette.LAGOON_AMOLED));
        assertTrue(isDark(Palette.BLUE_AMOLED));
        assertTrue(isDark(Palette.PORCELAIN_DARK));
    }
}
