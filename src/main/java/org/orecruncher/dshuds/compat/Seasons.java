// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

package org.orecruncher.dshuds.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import org.orecruncher.dshuds.ModBase;
import org.orecruncher.lib.Localization;

import net.minecraft.world.World;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import sereneseasons.api.season.ISeasonState;
import sereneseasons.api.season.SeasonHelper;
import sereneseasons.config.SeasonsConfig;

/**
 * The season where the player is, for the clock (the 26.x line's ISeasonalInformation, as far as the clock asks it).
 * <p>
 * With Dynamic Surroundings installed, its answer (its ClientSeasons, asked by reflection, as this mod doesn't need
 * it): Serene Seasons where it gives the dimension seasons, its own simulated seasons where they are on. Without it,
 * or with one older than 4.1.0 (no ClientSeasons), Serene Seasons' own, in the dimensions it gives seasons to. Where
 * there are none, the watch shows the moon's phase.
 */
@SideOnly(Side.CLIENT)
public final class Seasons {

    private static final boolean SERENE_SEASONS = Loader.isModLoaded("sereneseasons");
    // Dynamic Surroundings' ClientSeasons.subSeason(World), or null without it (or with one too old to have it)
    private static final MethodHandle DYNAMIC_SURROUNDINGS = findDynamicSurroundings();
    private static boolean dynamicSurroundingsFailed;

    private Seasons() {
    }

    private static MethodHandle findDynamicSurroundings() {
        if (!Loader.isModLoaded("dsurround"))
            return null;
        try {
            var type = Class.forName("org.orecruncher.dsurround.api.ClientSeasons");
            return MethodHandles.publicLookup().findStatic(type, "subSeason", MethodType.methodType(int.class, World.class));
        } catch (ReflectiveOperationException | LinkageError e) {
            ModBase.log().info("Dynamic Surroundings has no ClientSeasons (before 4.1.0): seasons from Serene Seasons only");
            return null;
        }
    }

    /**
     * The season now, or null where there are no seasons
     */
    @Nullable
    public static Season of(@Nullable final World world) {
        if (world == null)
            return null;
        if (DYNAMIC_SURROUNDINGS != null && !dynamicSurroundingsFailed) {
            try {
                return Season.of((int) DYNAMIC_SURROUNDINGS.invokeExact(world));
            } catch (VirtualMachineError fatal) {
                throw fatal;
            } catch (Throwable t) {
                // Asked again no more; Serene Seasons' own from here on
                dynamicSurroundingsFailed = true;
                ModBase.log().error("Dynamic Surroundings' season failed; Serene Seasons' only from here on", t);
            }
        }
        if (!SERENE_SEASONS)
            return null;
        return SereneSeasons.of(world);
    }

    /**
     * A season: which (0 spring to 3 winter) and how far through it (-1 early, 0 mid, 1 late)
     */
    public static final class Season {
        public final int season;
        public final int subSeason;

        Season(final int season, final int subSeason) {
            this.season = season;
            this.subSeason = subSeason;
        }

        /**
         * From a sub-season of the year, 0 early spring to 11 late winter (Dynamic Surroundings' ClientSeasons);
         * null for anything else (-1, no seasons)
         */
        @Nullable
        static Season of(final int yearSubSeason) {
            if (yearSubSeason < 0 || yearSubSeason > 11)
                return null;
            return new Season(yearSubSeason / 3, yearSubSeason % 3 - 1);
        }

        /**
         * As the clock's text shows it: "Early Spring"
         */
        @Nonnull
        public String translated() {
            var type = SeasonType.values()[this.season + 1];
            var part = SeasonType.SubType.values()[this.subSeason + 2];
            return Localization.format("dshuds.season.format", Localization.loadString("dshuds.season." + part.getValue()),
                    Localization.loadString("dshuds.season." + type.getValue()));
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
            final SeasonType.SubType sub = SeasonType.getSeasonSubType(state);
            final int part = sub == SeasonType.SubType.EARLY ? -1 : sub == SeasonType.SubType.LATE ? 1 : 0;
            return new Season(type.ordinal() - 1, part);
        }
    }
}
