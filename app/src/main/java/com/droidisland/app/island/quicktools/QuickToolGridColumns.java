package com.droidisland.app.island.quicktools;

/** Keep toolbox cards spacious on narrow phones. */
public final class QuickToolGridColumns {
    private QuickToolGridColumns() {}
    public static int forWidthDp(int widthDp) {
        return widthDp < 340 ? 1 : 2;
    }
}
