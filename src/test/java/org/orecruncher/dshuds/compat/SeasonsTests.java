// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

package org.orecruncher.dshuds.compat;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/**
 * Dynamic Surroundings' sub-seasons of the year (its ClientSeasons) as the clock's seasons
 */
public class SeasonsTests {

    @Test
    void subSeasonsOfTheYearBecomeSeasonAndPart() {
        var earlySpring = Seasons.Season.of(0);
        assertEquals(0, earlySpring.season);
        assertEquals(-1, earlySpring.subSeason);

        var midSummer = Seasons.Season.of(4);
        assertEquals(1, midSummer.season);
        assertEquals(0, midSummer.subSeason);

        var lateWinter = Seasons.Season.of(11);
        assertEquals(3, lateWinter.season);
        assertEquals(1, lateWinter.subSeason);
    }

    @Test
    void noSeasonIsNone() {
        assertNull(Seasons.Season.of(-1));
        assertNull(Seasons.Season.of(12), "out of the year");
    }
}
