// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

package org.orecruncher.dshuds.compat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/**
 * The time a sun Dynamic Surroundings holds (its ClientSky) stands for, as the clock shows it
 */
public class SkyTests {

    @Test
    void aSunAngleGivesTheGamesTimeOfDay() {
        // The game's day: 0 is 6 AM, 6000 noon, 12000 sunset, 18000 midnight
        assertEquals(6000L, Sky.timeOfDay(0F));
        assertEquals(12000L, Sky.timeOfDay(90F));
        assertEquals(18000L, Sky.timeOfDay(180F));
        assertEquals(0L, Sky.timeOfDay(270F));
        assertEquals(6000L, Sky.timeOfDay(360F));
    }

    @Test
    void aHeldSunKeepsTheDay() {
        // Day 4, at whatever time: held at midnight
        assertEquals(3 * 24000L + 18000L, Sky.worldTime(3 * 24000L + 2500L, 180F));
    }

    @Test
    void withoutOneTheGamesTimeStands() {
        assertEquals(75_321L, Sky.worldTime(75_321L, Float.NaN));
    }
}
