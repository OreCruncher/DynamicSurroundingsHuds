// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

package org.orecruncher.dshuds.compat;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import org.orecruncher.lib.Localization;

import net.minecraft.world.World;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import sereneseasons.api.season.ISeasonState;
import sereneseasons.api.season.SeasonHelper;
import sereneseasons.config.SeasonsConfig;

/**
 * The season where the player is, for the clock (the 26.x line's ISeasonalInformation, as far as the clock asks it):
 * Serene Seasons', in the dimensions it gives seasons to. Without it, or elsewhere, there are none, and the watch
 * shows the moon's phase.
 */
@SideOnly(Side.CLIENT)
public final class Seasons {

    private static final boolean SERENE_SEASONS = Loader.isModLoaded("sereneseasons");

    private Seasons() {
    }

    /**
     * The season now, or null where there are no seasons
     */
    @Nullable
    public static Season of(@Nullable final World world) {
        if (!SERENE_SEASONS || world == null)
            return null;
        return SereneSeasons.of(world);
    }

    /**
     * A season: which (0 spring to 3 winter) and how far through it (-1 early, 0 mid, 1 late)
     */
    public static final class Season {
        public final int season;
        public final int subSeason;
        private final SeasonType type;
        private final SeasonType.SubType subType;

        Season(@Nonnull final SeasonType type, @Nonnull final SeasonType.SubType subType) {
            this.type = type;
            this.subType = subType;
            this.season = type.ordinal() - 1;
            this.subSeason = subType == SeasonType.SubType.EARLY ? -1 : subType == SeasonType.SubType.LATE ? 1 : 0;
        }

        /**
         * As the clock's text shows it: "Early Spring"
         */
        @Nonnull
        public String translated() {
            return Localization.format("dshuds.season.format", Localization.loadString("dshuds.season." + this.subType.getValue()),
                    Localization.loadString("dshuds.season." + this.type.getValue()));
        }
    }

    // Names Serene Seasons' classes only once it is known to be there
    private static final class SereneSeasons {
        @Nullable
        static Season of(@Nonnull final World world) {
            if (!SeasonsConfig.isDimensionWhitelisted(world.provider.getDimension()))
                return null;
            final ISeasonState state = SeasonHelper.getSeasonState(world);
            final SeasonType type = SeasonType.getSeasonType(state);
            if (type == SeasonType.NONE)
                return null;
            return new Season(type, SeasonType.getSeasonSubType(state));
        }
    }
}
