// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

package org.orecruncher.dshuds.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import javax.annotation.Nonnull;

import org.orecruncher.dshuds.ModBase;

import net.minecraft.world.World;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Where the sun is and the time of day it stands for, for the clock. A dimension whose sun never moves can have one
 * held by Dynamic Surroundings (its dimension configs' sunAngle: the Twilight Forest's is midnight, under its starry
 * sky, where the game's sun reads noon forever), which its effects and sounds follow; with Dynamic Surroundings 4.1.0+
 * installed, the clock follows it too (its ClientSky, asked by reflection, as this mod doesn't need it). Elsewhere,
 * without it, or with an older one, the game's sun and time.
 */
@SideOnly(Side.CLIENT)
public final class Sky {

    private static boolean dynamicSurroundingsFailed;

    private Sky() {
    }

    // Looked up as the clock first asks, not as this class loads (the tests have no mod loader)
    private static final class Lookup {
        // Dynamic Surroundings' ClientSky.heldSunAngle(World), or null without it (or with one too old to have it)
        static final MethodHandle DYNAMIC_SURROUNDINGS = findDynamicSurroundings();
    }

    private static MethodHandle findDynamicSurroundings() {
        if (!Loader.isModLoaded("dsurround"))
            return null;
        try {
            var type = Class.forName("org.orecruncher.dsurround.api.ClientSky");
            return MethodHandles.publicLookup().findStatic(type, "heldSunAngle", MethodType.methodType(float.class, World.class));
        } catch (ReflectiveOperationException | LinkageError e) {
            ModBase.log().info("Dynamic Surroundings has no ClientSky (before 4.1.0): the clock follows the game's sun");
            return null;
        }
    }

    /**
     * The sun's angle Dynamic Surroundings holds in the world's dimension, in degrees (0 noon, 180 midnight); NaN for
     * the game's own
     */
    private static float held(@Nonnull final World world) {
        if (dynamicSurroundingsFailed || Lookup.DYNAMIC_SURROUNDINGS == null)
            return Float.NaN;
        try {
            return (float) Lookup.DYNAMIC_SURROUNDINGS.invokeExact(world);
        } catch (VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable t) {
            // Asked again no more; the game's sun from here on
            dynamicSurroundingsFailed = true;
            ModBase.log().error("Dynamic Surroundings' sun failed; the clock follows the game's from here on", t);
            return Float.NaN;
        }
    }

    /**
     * Where the sun is through the day, 0 at noon to 1 (World.getCelestialAngle's)
     */
    public static float celestialAngle(@Nonnull final World world) {
        var held = held(world);
        return Float.isNaN(held) ? world.getCelestialAngle(1F) : held / 360F;
    }

    /**
     * The world's time, in ticks (World.getWorldTime's: 0 is 6 AM on the first day): where the sun is held, the time of
     * day it stands for on the day it is
     */
    public static long worldTime(@Nonnull final World world) {
        return worldTime(world.getWorldTime(), held(world));
    }

    static long worldTime(long time, float heldSunAngle) {
        if (Float.isNaN(heldSunAngle))
            return time;
        return Math.floorDiv(time, 24000L) * 24000L + timeOfDay(heldSunAngle);
    }

    /**
     * The time of day, in ticks from 6 AM as the game counts them, a sun angle stands for (degrees: noon 0, sunset 90,
     * midnight 180, sunrise 270)
     */
    static long timeOfDay(float sunAngle) {
        long ticks = 6000L + Math.round(sunAngle / 360D * 24000D);
        return Math.floorMod(ticks, 24000L);
    }
}
