// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

// 26.x source: common/src/main/java/org/orecruncher/dsurround/config/PocketWatchStyle.java @ 9c13f29c0b

package org.orecruncher.dshuds.config;

import net.minecraft.util.ResourceLocation;

/**
 * The look of the pocket watch. Each is an atlas of its own laid out the same way (see ClockOverlay), so only the
 * texture changes.
 */
public enum PocketWatchStyle {
    CLASSIC("textures/pocket_watch.png"),
    SQUARE("textures/pocket_watch_square.png");

    private final ResourceLocation texture;

    PocketWatchStyle(String texture) {
        this.texture = new ResourceLocation("dshuds", texture);
    }

    public ResourceLocation getTexture() {
        return this.texture;
    }
}
