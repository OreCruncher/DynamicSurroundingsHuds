// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

package org.orecruncher.dshuds;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.orecruncher.dshuds.config.ClockStyle;
import org.orecruncher.dshuds.config.CompassStyle;
import org.orecruncher.dshuds.config.LightLevelColors;
import org.orecruncher.dshuds.config.LightLevelMode;
import org.orecruncher.dshuds.config.PotionHudAnchor;

import net.minecraftforge.common.config.Configuration;

/**
 * A config written by the Forge @Config layout before 4.0.0 keeps its choices in the new one (ModOptions): each
 * option moved, the int options read as their enums' constants, the compass's and clock's switches as their styles'
 * NONE, and the old categories gone from the file.
 */
public class ModOptionsMigrationTests {

    // As Forge's ConfigManager wrote config/dshuds.cfg for 3.6.0.0, every value changed from its default
    private static final String OLD = String.join("\n",
            "# Configuration file",
            "",
            "clockhud {",
            "    B:enable=false",
            "}",
            "",
            "compasshud {",
            "    S:coordFormat=x: %1$d, z: %3$d",
            "    B:enable=true",
            "    I:style=4",
            "    D:transparency=0.4",
            "}",
            "",
            "lightlevelhud {",
            "    I:colors=0",
            "    I:displayMode=1",
            "    B:hideSafe=true",
            "    B:indicateCaution=true",
            "    I:range=24",
            "    I:spawnThreshold=9",
            "}",
            "",
            "logging {",
            "    B:enableLogging=true",
            "    B:enableVersionCheck=false",
            "    B:hideChatNotices=true",
            "}",
            "",
            "potionhud {",
            "    I:anchor=1",
            "    B:enabled=false",
            "    I:leftOffset=10",
            "    B:none=true",
            "    D:scale=0.5",
            "    I:topOffset=12",
            "    D:transparency=0.6",
            "}",
            "");

    // Forge's file constructor asks FML for the game folder, which nothing sets without the game: any folder will do
    static {
        try {
            var home = Class.forName("net.minecraftforge.fml.relauncher.FMLInjectionData").getDeclaredField("minecraftHome");
            home.setAccessible(true);
            home.set(null, new File(System.getProperty("java.io.tmpdir")));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static Configuration load(Path dir, String text) throws IOException {
        File file = dir.resolve("dshuds.cfg").toFile();
        Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
        Configuration config = new Configuration(file);
        config.load();
        ModOptions.load(config);
        return config;
    }

    @Test
    void everyOldChoiceIsKept(@TempDir Path dir) throws IOException {
        load(dir, OLD);
        assertTrue(ModOptions.general.enableLogging);
        assertFalse(ModOptions.general.enableVersionCheck);
        assertTrue(ModOptions.general.hideChatNotices);

        assertSame(CompassStyle.ROSE_1, ModOptions.compassAndClock.compassStyle, "style 4 was the first rose");
        assertSame(ClockStyle.NONE, ModOptions.compassAndClock.clockStyle, "the clock was off");

        assertSame(LightLevelMode.BLOCK_SKY, ModOptions.lightLevel.mode, "mode 1 was block and sky");
        assertSame(LightLevelColors.BRIGHT, ModOptions.lightLevel.colors);
        assertEquals(24, ModOptions.lightLevel.range);
        assertEquals(9, ModOptions.lightLevel.spawnThreshold);
        assertTrue(ModOptions.lightLevel.hideSafe);

        assertTrue(ModOptions.potionHud.none);
        assertFalse(ModOptions.potionHud.enabled);
        assertEquals(0.6F, ModOptions.potionHud.transparency, 1e-6F);
        assertEquals(10, ModOptions.potionHud.leftOffset);
        assertEquals(12, ModOptions.potionHud.topOffset);
        assertEquals(0.5F, ModOptions.potionHud.scale, 1e-6F);
        assertSame(PotionHudAnchor.TOP_RIGHT, ModOptions.potionHud.anchor);
    }

    @Test
    void aCompassSwitchedOffIsNone(@TempDir Path dir) throws IOException {
        load(dir, OLD.replace("B:enable=true", "B:enable=false"));
        assertSame(CompassStyle.NONE, ModOptions.compassAndClock.compassStyle);
    }

    @Test
    void aClockLeftOnTakesTheNewDefault(@TempDir Path dir) throws IOException {
        load(dir, OLD.replace("clockhud {\n    B:enable=false", "clockhud {\n    B:enable=true"));
        assertSame(ClockStyle.POCKET_WATCH, ModOptions.compassAndClock.clockStyle);
    }

    @Test
    void theOldCategoriesLeaveTheFile(@TempDir Path dir) throws IOException {
        Configuration config = load(dir, OLD);
        for (String old : new String[]{"logging", "compasshud", "clockhud", "lightlevelhud"})
            assertFalse(config.hasCategory(old), old + " is still there");
        assertNull(config.getCategory(ModOptions.CATEGORY_POTION_HUD).get("anchor"), "the old potion options stay");
    }

    @Test
    void aNewConfigHasTheDefaults(@TempDir Path dir) throws IOException {
        load(dir, "");
        assertSame(CompassStyle.TRANSPARENT_WITH_INDICATOR, ModOptions.compassAndClock.compassStyle);
        assertSame(ClockStyle.POCKET_WATCH, ModOptions.compassAndClock.clockStyle);
        assertSame(LightLevelMode.BLOCK, ModOptions.lightLevel.mode);
        assertEquals(16, ModOptions.lightLevel.range);
        assertEquals(7, ModOptions.lightLevel.spawnThreshold);
        assertEquals(1F, ModOptions.compassAndClock.scale, 1e-6F);
        assertSame(PotionHudAnchor.TOP_LEFT, ModOptions.potionHud.anchor);
    }
}
