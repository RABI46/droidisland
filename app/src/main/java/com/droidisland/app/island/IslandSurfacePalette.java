package com.droidisland.app.island;

import com.droidisland.app.model.DesignLanguage;
/** A selected island theme determines its surface, independently from the app's settings UI theme. */
public final class IslandSurfacePalette {
    public final int top, bottom, edge;
    public final boolean gradient;
    private IslandSurfacePalette(int top, int bottom, int edge, boolean gradient) {
        this.top=top;this.bottom=bottom;this.edge=edge;this.gradient=gradient;
    }
    public static IslandSurfacePalette resolve(DesignLanguage design,int opacity,int materialAccent) {
        if (design == DesignLanguage.GLASS) {
            int alpha=Math.round(Math.max(0,Math.min(100,opacity))*255f/100f);
            return new IslandSurfacePalette(0xe82a3846,(alpha<<24)|0x101a24,0x75d7ebff,true);
        }
        if (design == DesignLanguage.MATERIAL3) {
            int tinted=blend(0xff17191e,materialAccent,0.12f);
            return new IslandSurfacePalette(tinted,tinted,0,false);
        }
        return new IslandSurfacePalette(0xff000000,0xff000000,0,false);
    }
    private static int blend(int base,int accent,float ratio) {
        int value=0xff000000;
        for(int shift=0;shift<=16;shift+=8) {
            int b=(base>>>shift)&255,a=(accent>>>shift)&255;
            value|=Math.round(b+(a-b)*ratio)<<shift;
        }
        return value;
    }
}
