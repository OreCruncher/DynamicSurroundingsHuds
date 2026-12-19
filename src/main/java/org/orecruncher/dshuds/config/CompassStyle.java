// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

// 26.x source: common/src/main/java/org/orecruncher/dsurround/config/CompassStyle.java @ 9c13f29c0b

package org.orecruncher.dshuds.config;

import net.minecraft.util.ResourceLocation;

/**
 * How the compass is drawn. NONE is last here (first on the 26.x line) so the constants' order is that of the int
 * option it came from, 0 to 6: a config written before keeps its style (ConfigProcessor reads a number as the
 * ordinal).
 */
public enum CompassStyle {
    OPAQUE(0),
    TRANSPARENT(1),
    OPAQUE_WITH_INDICATOR(2),
    TRANSPARENT_WITH_INDICATOR(3),
    ROSE_1("textures/compass_rose_1.png"),
    ROSE_2("textures/compass_rose_2.png"),
    ROSE_3("textures/compass_rose_3.png"),
    NONE;

    private final ResourceLocation texture;
    private final int spriteNumber;
    private final boolean isRose;

    /**
     * No compass display
     */
    CompassStyle() {
        this.texture = null;
        this.spriteNumber = 0;
        this.isRose = false;
    }

    /**
     * A band: one of the styles in the band texture
     */
    CompassStyle(int sprite) {
        this.texture = new ResourceLocation("dshuds", "textures/compass.png");
        this.spriteNumber = sprite;
        this.isRose = false;
    }

    /**
     * A rose: a whole texture of its own, laid flat and turned with the heading
     */
    CompassStyle(String texture) {
        this.texture = new ResourceLocation("dshuds", texture);
        this.spriteNumber = 0;
        this.isRose = true;
    }

    /**
     * Whether the compass is displayed at all
     */
    public boolean isShown() {
        return this != NONE;
    }

    /**
     * The style's texture; null for NONE
     */
    public ResourceLocation getTexture() {
        return this.texture;
    }

    public int getSpriteNumber() {
        return this.spriteNumber;
    }

    public boolean isRose() {
        return this.isRose;
    }
}
