// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

// 26.x source: common/src/main/java/org/orecruncher/dsurround/config/LightLevelMode.java @ 9c13f29c0b

package org.orecruncher.dshuds.config;

/**
 * Which light the light level overlay shows on each block. BLOCK_SKY comes before SKY here (after it on the 26.x
 * line) so the constants' order is that of the int option it came from (0 block, 1 block and sky): a config written
 * before keeps its choice.
 */
public enum LightLevelMode {
    /**
     * Light from torches, lava and other blocks: what decides spawning in most dimensions
     */
    BLOCK,
    /**
     * The brighter of the two: the light a mob sees
     */
    BLOCK_SKY,
    /**
     * Light from the sky, as it is now (darker at night and in storms)
     */
    SKY
}
