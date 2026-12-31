package com.droidisland.app.theme;

/** Android-independent preference decoding and application palette selection. */
public final class AppAppearancePolicy {
    private AppAppearancePolicy() {}

    public enum Mode { SYSTEM, LIGHT, AMOLED, PORCELAIN, HARMONY }
    public enum Accent { LAGOON, BLUE }
    public enum Palette {
        LAGOON_LIGHT, LAGOON_AMOLED, BLUE_LIGHT, BLUE_AMOLED,
        PORCELAIN_LIGHT, PORCELAIN_DARK, HARMONY_LIGHT
    }

    public static Mode decodeMode(String stored) {
        if (stored != null) {
            try { return Mode.valueOf(stored); } catch (IllegalArgumentException ignored) { }
        }
        return Mode.SYSTEM;
    }

    public static Accent decodeAccent(String stored) {
        if (stored != null) {
            try { return Accent.valueOf(stored); } catch (IllegalArgumentException ignored) { }
        }
        return Accent.LAGOON;
    }

    public static Palette resolve(Mode mode, Accent accent, boolean systemDark) {
        if (mode == Mode.HARMONY) return Palette.HARMONY_LIGHT;
        if (mode == Mode.PORCELAIN) return systemDark ? Palette.PORCELAIN_DARK : Palette.PORCELAIN_LIGHT;
        boolean dark = mode == Mode.AMOLED || (mode == Mode.SYSTEM && systemDark);
        if (accent == Accent.BLUE) return dark ? Palette.BLUE_AMOLED : Palette.BLUE_LIGHT;
        return dark ? Palette.LAGOON_AMOLED : Palette.LAGOON_LIGHT;
    }

    public static boolean isDark(Palette palette) {
        return palette == Palette.LAGOON_AMOLED || palette == Palette.BLUE_AMOLED || palette == Palette.PORCELAIN_DARK;
    }
}
