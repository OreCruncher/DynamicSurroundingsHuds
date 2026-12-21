// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

// 26.x source: common/src/main/java/org/orecruncher/dsurround/lib/gui/ColorGradient.java @ 9c13f29c0b

package org.orecruncher.dshuds.lib.gui;

/**
 * A color running from one to another over a span (the clock text's, from midnight to noon). The colors are RGB,
 * where the 26.x line's are its TextColor.
 */
public class ColorGradient {

    private final int sRed;
    private final int sGreen;
    private final int sBlue;
    private final int eRed;
    private final int eGreen;
    private final int eBlue;
    private final float scale;

    public ColorGradient(int start, int end, float scale) {
        this.scale = scale;
        this.sRed = (start >> 16) & 0xFF;
        this.sGreen = (start >> 8) & 0xFF;
        this.sBlue = start & 0xFF;
        this.eRed = (end >> 16) & 0xFF;
        this.eGreen = (end >> 8) & 0xFF;
        this.eBlue = end & 0xFF;
    }

    public int getRGBColor(float delta) {
        var ratio = delta / this.scale;
        var red = (int) lerp(ratio, this.sRed, this.eRed);
        var green = (int) lerp(ratio, this.sGreen, this.eGreen);
        var blue = (int) lerp(ratio, this.sBlue, this.eBlue);
        return (red & 0xFF) << 16 | (green & 0xFF) << 8 | blue & 0xFF;
    }

    private static float lerp(float delta, float start, float end) {
        return start + delta * (end - start);
    }
}
