// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

// 26.x source: common/src/main/java/org/orecruncher/dsurround/gui/overlay/ClockOverlay.java @ 9c13f29c0b

package org.orecruncher.dshuds.gui.overlay;

import java.util.ArrayList;
import java.util.List;

import org.orecruncher.dshuds.ModOptions;
import org.orecruncher.dshuds.compat.Seasons;
import org.orecruncher.dshuds.compat.Sky;
import org.orecruncher.dshuds.config.ClockStyle;
import org.orecruncher.lib.MinecraftClock;
import org.orecruncher.dshuds.lib.gui.ColorGradient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHandSide;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Shows the time while a clock is held or looked at in an item frame: as text above the hot bar, or as a pocket
 * watch above the crosshair: its hands at the time, a dome window under twelve showing day or night (as Minecraft's
 * clock does), and a window above six showing the season (or, without a seasons mod, the moon's phase). With the
 * margin option the watch is shown in a side or corner of the screen instead, while a clock is in the hot bar.
 * <p>
 * Where compasses wobble (a dimension that isn't a surface world, as vanilla's clock spins there), vanilla's clock
 * can't be read: the watch's hands and day disc spin, and the text leaves out the time. A clock is vanilla's or
 * Serene Seasons' season clock, as the 26.x line's clock tags have it (its calendar).
 * <p>
 * The time, the hands and the day disc follow a sun Dynamic Surroundings holds in a dimension whose sun never moves
 * ({@link Sky}): the Twilight Forest's clock reads midnight, as its sky is a night and its sounds are the night's.
 */
@SideOnly(Side.CLIENT)
public final class ClockOverlay extends AbstractOverlay {

    /**
     * Offset from the bottom of the screen for writing display text. 68 is the offset for the
     * "now playing" text that displays when playing a record in a jukebox. Position above that.
     */
    private static final int BOTTOM_OFFSET = 68 + 20;

    // The pocket watch atlas, one per PocketWatchStyle, each sampled smoothly (its .mcmeta) and all laid out the
    // same way. Laid out here in units of a 256x256 grid; the files have twice that resolution, which the UVs
    // (fractions of the size given) don't need to know. The watch is
    // the top left 128x128, its dial centered at (64, 74); the glass (hub cap and glare) is the 128x128 below it.
    // The season and moon discs are 64x64 and turn about their centers, on the dial's center; the day disc is 32x32
    // and turns about its center, 10 above the dial's. The hands are 16x64, pointing up, and turn about (8, 48).
    private static final int ATLAS_SIZE = 256;
    private static final int WATCH_SIZE = 128;
    private static final int DIAL_X = 64;
    private static final int DIAL_Y = 74;
    private static final int GLASS_V = 128;
    private static final int DISC_SIZE = 64;
    private static final int SEASON_DISC_U = 128;
    private static final int MOON_DISC_U = 192;
    private static final int DAY_DISC_U = 160;
    private static final int DAY_DISC_V = 64;
    private static final int DAY_DISC_SIZE = 32;
    private static final int DAY_DISC_Y = -10;
    private static final int HAND_WIDTH = 16;
    private static final int HAND_HEIGHT = 64;
    private static final int HAND_PIVOT_X = 8;
    private static final int HAND_PIVOT_Y = 48;
    private static final int HOUR_HAND_U = 128;
    private static final int MINUTE_HAND_U = 144;
    private static final int HANDS_V = 64;

    // 96 GUI pixels across at a scale of 1: about a texture pixel per screen pixel at GUI scale 3
    private static final float WATCH_DRAW_SCALE = 0.75F;
    // How far the watch is squashed vertically to lay it back, as the compass rose is (1 is upright). The disc and
    // hands turn before the squash, so they stay on the tilted face.
    private static final float WATCH_TILT = 1F;
    // Space between the bottom of the watch and the crosshair, and between the watch and the compass beside it
    private static final float CROSSHAIR_GAP = 10F;
    private static final float COMPASS_GAP = 8F;
    // In the margin the watch is smaller: 64 GUI pixels across at a scale of 1
    private static final float MARGIN_WATCH_DRAW_SCALE = 0.5F;

    // The season disc turns a quarter per season; early and late turn it a third of that either side, so the
    // icon is arriving or leaving the window. The moon disc turns an eighth per phase. Both ease to a new position
    // rather than jumping.
    static final float SUB_SEASON_TURN = 30F;
    static final float DISC_TURN_PER_TICK = 2F;

    // The hands tick once a game minute (1000 / 60 ticks). Each tick the minute hand overshoots its mark by a
    // little and settles back over the first part of the minute.
    static final double GAME_MINUTE = 1000D / 60D;
    static final double TICK_OVERSHOOT = 1.5D;
    static final double TICK_SETTLE = 0.15D;

    // The 26.x line's ColorPalette.DARK_VIOLET and SUN_GLOW
    static final int DARK_VIOLET = 0x9400D3;
    static final int SUN_GLOW = 0xFFCC33;

    private final CompassOverlay compass;
    private final MarginLayout marginLayout;
    private final Clock clock = new Clock();
    private final CompassOverlay.CompassWobble wobbler = new CompassOverlay.CompassWobble();
    private boolean spinRandomly;
    private final ColorGradient gradient;
    private final List<String> clockDisplay = new ArrayList<>(2);
    private boolean textShown;
    private ClockStyle style;
    private int renderWidth;
    private int renderHeight;
    private int color;

    private boolean watchShown;
    private ResourceLocation texture;
    private boolean inMargin;
    private float scale;
    private int side;
    private long lastDayTime;
    private long dayTime;
    private float lastSunAngle;
    private float sunAngle;
    private boolean seasonDisc;
    private float lastDiscAngle;
    private float discAngle;

    // Serene Seasons' season clock, if it is installed: looked up once items are registered
    private Item seasonClock;
    private boolean seasonClockLooked;

    public ClockOverlay(CompassOverlay compass, MarginLayout marginLayout) {
        this.compass = compass;
        this.marginLayout = marginLayout;
        this.gradient = new ColorGradient(DARK_VIOLET, SUN_GLOW, 180F);
        this.style = ModOptions.compassAndClock.clockStyle;
        this.texture = ModOptions.compassAndClock.watchStyle.getTexture();
    }

    @Override
    public void tick(Minecraft client) {
        boolean watchWasShown = this.watchShown;
        this.textShown = false;
        this.watchShown = false;
        this.spinRandomly = false;
        this.inMargin = ModOptions.compassAndClock.showInMargin;

        this.style = ModOptions.compassAndClock.clockStyle;
        EntityPlayer player = client.player;
        World world = client.world;
        if (this.style.isShown() && player != null && world != null) {
            var mainHandShow = this.isClock(player.getHeldItemMainhand());
            var offHandShow = this.isClock(player.getHeldItemOffhand());
            var framed = framedItem(client.objectMouseOver);
            var framedShow = this.isClock(framed);
            var held = mainHandShow || offHandShow || framedShow;
            // Spins if a clock looked at wobbles here; in the margin, unless one of the clocks carried works here
            if (!held && this.inMargin)
                this.spinRandomly = !MarginLayout.carries(player, stack -> this.isClock(stack) && !wobbles(world, stack));
            else
                this.spinRandomly = CompassOverlay.shouldSpin(mainHandShow, mainHandShow && wobbles(world, player.getHeldItemMainhand()),
                        offHandShow, offHandShow && wobbles(world, player.getHeldItemOffhand()))
                        || framedShow && wobbles(world, framed);
            this.wobbler.update(world.getTotalWorldTime());

            // The text stays with holding the clock; in the margin the watch shows while one is in the hot bar
            if (held && this.style.showText())
                this.textShown = this.tickText(world, client.fontRenderer);
            if (this.style.showWatch() && (held || this.inMargin && MarginLayout.carries(player, this::isClock))) {
                // Beside the compass, if it is showing, on the side of the hand holding the clock
                var arm = mainHandShow ? player.getPrimaryHand() : offHandShow ? player.getPrimaryHand().opposite() : EnumHandSide.RIGHT;
                this.side = arm == EnumHandSide.RIGHT ? 1 : -1;
                this.tickWatch(world, !watchWasShown);
                this.watchShown = true;
            }
        }

        if (this.watchShown && this.inMargin) {
            float size = WATCH_SIZE * this.scale * MARGIN_WATCH_DRAW_SCALE;
            this.marginLayout.setWatch(size, size);
        } else {
            this.marginLayout.setWatch(0F, 0F);
        }
    }

    /**
     * Works out the text, if there is any: none for a spinning clock with no season to show
     */
    private boolean tickText(World world, FontRenderer font) {
        this.clockDisplay.clear();
        if (!this.spinRandomly) {
            this.clock.update(world, Sky.worldTime(world));
            this.clockDisplay.add(this.clock.getFormattedTime());
        }
        var season = Seasons.of(world);
        if (season != null)
            this.clockDisplay.add(season.translated());
        if (this.clockDisplay.isEmpty())
            return false;

        this.renderWidth = font.getStringWidth(this.clockDisplay.get(0));
        if (this.clockDisplay.size() > 1)
            this.renderWidth = Math.max(this.renderWidth, font.getStringWidth(this.clockDisplay.get(1)));

        this.renderHeight = this.clockDisplay.size() == 1 ? font.FONT_HEIGHT - 2 : font.FONT_HEIGHT * 2;

        // Calculate the color this tick
        // The sun angle is in degrees, 0 at noon
        this.color = textColor(this.gradient, celestialAngle(world));
        return true;
    }

    private void tickWatch(World world, boolean justShown) {
        this.scale = ModOptions.compassAndClock.scale;
        this.texture = ModOptions.compassAndClock.watchStyle.getTexture();

        // The hands follow the day time between ticks; a jump (the time being set) moves them straight there
        var time = Sky.worldTime(world);
        boolean jumped = justShown || Math.abs(time - this.dayTime) > 100;
        this.lastDayTime = jumped ? time : this.dayTime;
        this.dayTime = time;

        // The day disc follows the sun, not the clock: where it is in the sky, with vanilla's sun speeding up and
        // slowing through the day and a mod's longer or shorter days; with the hands, a jump goes straight there
        var sun = celestialAngle(world) * 360F;
        this.lastSunAngle = jumped ? sun : this.sunAngle;
        this.sunAngle = sun;

        // The lower disc eases to the season or the moon's phase
        var season = Seasons.of(world);
        this.seasonDisc = season != null;
        var target = season != null ? seasonDiscAngle(season.season, season.subSeason) : moonDiscAngle(world.getMoonPhase());
        this.lastDiscAngle = justShown ? target : this.discAngle;
        this.discAngle = justShown ? target : turnToward(this.discAngle, target, DISC_TURN_PER_TICK);
    }

    /**
     * Where the sun is through the day, 0 at noon to 1 (World.getCelestialAngle's, or the sun Dynamic Surroundings
     * holds; the 26.x line's DayCycle gives it in degrees)
     */
    private static float celestialAngle(World world) {
        return Sky.celestialAngle(world);
    }

    /**
     * OreLib's clock, told the time rather than reading the world's, so it can show a held sun's
     */
    private static final class Clock extends MinecraftClock {
        void update(World world, long time) {
            this.update(world);
            // Floored: a mod setting the time below 0 made the hour and minute negative ("6:-30 AM")
            this.day = (int) Math.floorDiv(time, 24000L);
            time = Math.floorMod(time, 24000L);
            this.day++; // It's day 1, not 0
            this.hour = (int) (time / 1000);
            time -= this.hour * 1000L;
            this.minute = (int) (time / 16.666D);
            this.hour += 6;
            if (this.hour >= 24) {
                this.hour -= 24;
                this.day++;
            }
            this.isAM = this.hour < 12;
        }
    }

    /**
     * The clock text's color for the time of day (0 to 1, from the sun's angle; 0 is noon): along the gradient from
     * midnight (0 degrees) to noon (180), and back. Fully opaque.
     */
    static int textColor(ColorGradient gradient, float timeOfDay) {
        // 0 is noon, 180 is midnight. Need to normalize so that midnight 0.
        var angleDegrees = timeOfDay * 360F + 180;
        // Wrap
        if (angleDegrees >= 360)
            angleDegrees -= 360;
        // Are we to decrease rather than increase toward noon?
        if (angleDegrees >= 180)
            angleDegrees = 360 - angleDegrees;
        return 0xFF000000 | gradient.getRGBColor(angleDegrees);
    }

    /**
     * The hour hand's angle, in degrees clockwise from twelve, for a day time (0 is 6 AM). It goes around twice a
     * day, as a watch's does.
     */
    static float hourHandAngle(double dayTime) {
        return (float) (positiveModulo(dayTime / 1000D + 6D, 12D) * 30D);
    }

    /**
     * The minute hand's angle, in degrees clockwise from twelve: around once an hour (1000 ticks)
     */
    static float minuteHandAngle(double dayTime) {
        return (float) (positiveModulo(dayTime, 1000D) * 0.36D);
    }

    /**
     * The day time the hands show: whole game minutes, so they tick from one minute mark to the next (a game
     * minute is a little under a second) rather than sweeping
     */
    static double tickedTime(double dayTime) {
        return Math.floor(dayTime / GAME_MINUTE) * GAME_MINUTE;
    }

    /**
     * How far past its mark the minute hand is, in degrees, just after a tick: it overshoots and settles back
     */
    static float tickOvershoot(double dayTime) {
        var sinceTick = positiveModulo(dayTime, GAME_MINUTE) / GAME_MINUTE;
        return sinceTick < TICK_SETTLE ? (float) (TICK_OVERSHOOT * (1D - sinceTick / TICK_SETTLE)) : 0F;
    }

    /**
     * How far to turn the day disc, in degrees clockwise: the sun (at the disc's top) up in the dome window at
     * noon, the moon (at its bottom) at midnight, telling noon from midnight on a twelve hour dial. The sun's angle
     * (0 at noon and 180 at midnight) turns the same way, so it is the disc's.
     */
    static float dayDiscAngle(float sunAngle) {
        return positiveModulo(sunAngle, 360F);
    }

    /**
     * How far to turn the season disc, in degrees clockwise, to bring a season (0 spring to 3 winter) to the
     * window: centered mid-season (sub-season 0), arriving early (-1) and leaving late (1)
     */
    static float seasonDiscAngle(int season, int subSeason) {
        return positiveModulo(season * 90F + subSeason * SUB_SEASON_TURN, 360F);
    }

    /**
     * How far to turn the moon disc, in degrees clockwise, to bring a phase (0 full, 4 new) to the window
     */
    static float moonDiscAngle(int phase) {
        return Math.floorMod(phase, 8) * 45F;
    }

    /**
     * Turns an angle toward a target by at most a step, the shorter way around (0 to 360)
     */
    static float turnToward(float current, float target, float maxStep) {
        var delta = MathHelper.wrapDegrees(target - current);
        if (Math.abs(delta) <= maxStep)
            return positiveModulo(target, 360F);
        return positiveModulo(current + Math.signum(delta) * maxStep, 360F);
    }

    // The 26.x line's Mth.positiveModulo and rotLerp, which 1.12.2's MathHelper doesn't have for these types
    static float positiveModulo(float numerator, float denominator) {
        return ((numerator % denominator) + denominator) % denominator;
    }

    static double positiveModulo(double numerator, double denominator) {
        return ((numerator % denominator) + denominator) % denominator;
    }

    static float rotLerp(float delta, float start, float end) {
        return start + delta * MathHelper.wrapDegrees(end - start);
    }

    private boolean isClock(ItemStack stack) {
        if (stack.isEmpty())
            return false;
        if (!this.seasonClockLooked) {
            this.seasonClockLooked = true;
            this.seasonClock = Item.getByNameOrId("sereneseasons:season_clock");
        }
        var item = stack.getItem();
        return item == Items.CLOCK || (this.seasonClock != null && item == this.seasonClock);
    }

    /**
     * Whether a clock can't tell the time here: vanilla's clock spins outside a surface world
     */
    private static boolean wobbles(World world, ItemStack stack) {
        return !world.provider.isSurfaceWorld() && stack.getItem() == Items.CLOCK;
    }

    private static ItemStack framedItem(RayTraceResult target) {
        Entity entity = target == null ? null : target.entityHit;
        return entity instanceof EntityItemFrame ? ((EntityItemFrame) entity).getDisplayedItem() : ItemStack.EMPTY;
    }

    @Override
    public void render(ScaledResolution resolution, float partialTick) {
        float guiWidth = (float) resolution.getScaledWidth_double();
        float guiHeight = (float) resolution.getScaledHeight_double();
        if (this.watchShown) {
            GuiDraw.begin(this.texture);
            try {
                if (this.inMargin) {
                    // The placement is the watch's center; the dial is below it
                    float size = this.scale * MARGIN_WATCH_DRAW_SCALE;
                    var placement = this.marginLayout.place(ModOptions.compassAndClock.marginPosition, guiWidth, guiHeight);
                    this.renderWatch(partialTick, placement.watchX(), placement.watchY() + (DIAL_Y - WATCH_SIZE / 2F) * size, size);
                } else {
                    // Above the crosshair, its bottom just clear of it; beside the compass if that is showing
                    float size = this.scale * WATCH_DRAW_SCALE;
                    float x = guiWidth / 2F;
                    if (this.compass.isShowing())
                        x += this.side * (this.compass.halfWidth() + COMPASS_GAP + WATCH_SIZE * size / 2F);
                    float y = guiHeight / 2F - CROSSHAIR_GAP - (WATCH_SIZE - DIAL_Y) * size * WATCH_TILT;
                    this.renderWatch(partialTick, x, y, size);
                }
            } finally {
                GuiDraw.end();
            }
        }
        if (this.textShown)
            this.renderText(resolution);
    }

    /**
     * Draws the watch with its dial's center at x, y
     */
    private void renderWatch(float partialTick, float x, float y, float size) {
        var time = this.lastDayTime + partialTick * (double) (this.dayTime - this.lastDayTime);
        float disc = rotLerp(partialTick, this.lastDiscAngle, this.discAngle);
        // The hands tick; the overshoot only while time runs, or a stopped clock would hold it
        var handTime = tickedTime(time);
        float overshoot = this.dayTime != this.lastDayTime ? tickOvershoot(time) : 0F;
        float hourHand = hourHandAngle(handTime);
        float minuteHand = minuteHandAngle(handTime) + overshoot;
        float dayDisc = dayDiscAngle(rotLerp(partialTick, this.lastSunAngle, this.sunAngle));
        if (this.spinRandomly) {
            // The hands and day disc turn together, as if the watch's works were running wild
            float spin = this.wobbler.getRandomlySpinningRotation(partialTick);
            hourHand = spin;
            minuteHand = spin * 12F;
            dayDisc = spin / 2F;
        }

        GlStateManager.pushMatrix();
        try {
            // From here on, in atlas pixels with the dial's center at the origin
            GlStateManager.translate(x, y, 0F);
            GlStateManager.scale(size, size * WATCH_TILT, 1F);

            // The discs show through the windows in the dial, so they go first; the glass goes over the hands
            this.drawTurned(disc, 0, this.seasonDisc ? SEASON_DISC_U : MOON_DISC_U, 0, DISC_SIZE, DISC_SIZE, DISC_SIZE / 2, DISC_SIZE / 2);
            this.drawTurned(dayDisc, DAY_DISC_Y, DAY_DISC_U, DAY_DISC_V, DAY_DISC_SIZE, DAY_DISC_SIZE, DAY_DISC_SIZE / 2, DAY_DISC_SIZE / 2);
            GuiDraw.blit(-DIAL_X, -DIAL_Y, 0, 0, WATCH_SIZE, WATCH_SIZE, ATLAS_SIZE, ATLAS_SIZE);
            this.drawTurned(hourHand, 0, HOUR_HAND_U, HANDS_V, HAND_WIDTH, HAND_HEIGHT, HAND_PIVOT_X, HAND_PIVOT_Y);
            this.drawTurned(minuteHand, 0, MINUTE_HAND_U, HANDS_V, HAND_WIDTH, HAND_HEIGHT, HAND_PIVOT_X, HAND_PIVOT_Y);
            GuiDraw.blit(-DIAL_X, -DIAL_Y, 0, GLASS_V, WATCH_SIZE, WATCH_SIZE, ATLAS_SIZE, ATLAS_SIZE);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    /**
     * Draws part of the atlas turned clockwise on screen about its pivot, the pivot placed a height above (less
     * than 0) or below the dial's center
     */
    private void drawTurned(float degrees, int y, int u, int v, int width, int height, int pivotX, int pivotY) {
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(0F, y, 0F);
            GlStateManager.rotate(degrees, 0F, 0F, 1F);
            GuiDraw.blit(-pivotX, -pivotY, u, v, width, height, ATLAS_SIZE, ATLAS_SIZE);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private void renderText(ScaledResolution resolution) {
        var font = Minecraft.getMinecraft().fontRenderer;
        var x = resolution.getScaledWidth() / 2;
        var y = resolution.getScaledHeight() - BOTTOM_OFFSET;

        if (this.clockDisplay.size() == 2)
            y -= font.FONT_HEIGHT / 2;

        // Vanilla's tooltip box, drawn at the GUI's own depth: a tooltip's is over everything
        GuiDraw.tooltipBackground(x - this.renderWidth / 2, y, this.renderWidth, this.renderHeight);
        drawCentered(font, this.clockDisplay.get(0), x, y, this.color);
        if (this.clockDisplay.size() == 2)
            drawCentered(font, this.clockDisplay.get(1), x, y + font.FONT_HEIGHT, this.color);
    }

    private static void drawCentered(FontRenderer font, String text, int x, int y, int color) {
        font.drawStringWithShadow(text, x - font.getStringWidth(text) / 2F, y, color);
    }
}
