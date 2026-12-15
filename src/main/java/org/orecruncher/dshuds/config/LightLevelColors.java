// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

// 26.x source: common/src/main/java/org/orecruncher/dsurround/config/LightLevelColors.java @ 9c13f29c0b

package org.orecruncher.dshuds.config;

/**
 * The colors the light level overlay draws its numbers in: Minecraft's chat colors, as the 26.x line's
 * (its ColorPalette's MC_ colors). In the order of the int option it came from (0 bright, 1 dark).
 */
public enum LightLevelColors {
    BRIGHT(0x55FF55, 0xFFFF55, 0xFF5555, 0x55FFFF),
    DARK(0x00AA00, 0xFFAA00, 0xAA0000, 0x00AAAA);

    private final int safe;
    private final int caution;
    private final int hazard;
    private final int noSpawn;

    LightLevelColors(int safe, int caution, int hazard, int noSpawn) {
        this.safe = safe;
        this.caution = caution;
        this.hazard = hazard;
        this.noSpawn = noSpawn;
    }

    /**
     * Bright enough that monsters can't spawn
     */
    public int safe() {
        return this.safe;
    }

    /**
     * Safe now, but monsters can spawn when the sky is darker (at night, in a storm)
     */
    public int caution() {
        return this.caution;
    }

    /**
     * Dark enough for monsters to spawn now
     */
    public int hazard() {
        return this.hazard;
    }

    /**
     * Monsters can't spawn on the block, however dark
     */
    public int noSpawn() {
        return this.noSpawn;
    }
}
