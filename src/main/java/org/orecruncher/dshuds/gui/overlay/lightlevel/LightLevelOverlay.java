// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

// 26.x source: common/src/main/java/org/orecruncher/dsurround/gui/overlay/lightlevel/LightLevelOverlay.java @ 9c13f29c0b

package org.orecruncher.dshuds.gui.overlay.lightlevel;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import org.orecruncher.dshuds.ModBase;
import org.orecruncher.dshuds.ModOptions;
import org.orecruncher.dshuds.config.LightLevelColors;
import org.orecruncher.dshuds.config.LightLevelMode;
import org.orecruncher.dshuds.gui.overlay.AbstractOverlay;
import org.orecruncher.dshuds.gui.overlay.MarginLayout;
import org.orecruncher.lib.Localization;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.IWorldEventListener;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Shows the light level on the blocks around the player that a monster could stand on, colored by whether one could
 * spawn there, turned on and off with a key. The numbers lie flat on the blocks, drawn in the world by
 * {@link LightLevelRenderer}. On screen, a legend in the bottom right corner says what the colors mean: above the
 * compass and watch if they are shown in that corner, and above the hot bar if the screen is too narrow for both.
 * <p>
 * The work is kept off the frame: {@link LightLevelField} keeps what it found a section at a time and looks again
 * only where something changed; each tick the colors and numbers for every combination of light are worked out once
 * (for the sky's darkness now), and a frame only looks them up and writes a quad per block in view.
 * <p>
 * Changes come from a listener on the player's world (1.12.2's IWorldEventListener, where the 26.x line has events of
 * its own): block updates, each block's light (marking its section), and the block ranges 1.12.2 marks for a chunk's
 * arrival. Only the player's world, on the game's thread: a mod (Futurepack) sets blocks in a client world of its own
 * from its own thread.
 */
@SideOnly(Side.CLIENT)
public final class LightLevelOverlay extends AbstractOverlay {

    private static final int LEGEND_BACKGROUND = 0x90505050;
    private static final int LEGEND_TEXT = 0xFFE0E0E0;
    private static final int LEGEND_PADDING = 3;
    private static final int SWATCH_SIZE = 7;
    private static final int SWATCH_GAP = 4;
    // Space between the legend and the screen's edges, as the compass and watch keep in the margin
    private static final int EDGE_GAP = 6;
    // The hot bar is 182 wide, centered; above it the health, armor and food bars
    private static final int HOT_BAR_HALF_WIDTH = 91;
    private static final int HOT_BAR_CLEARANCE = 60;
    // The sky's darkness when monsters spawn, 1.12.2 having no light test per dimension; block light alone never
    // keeps them away (newer Minecraft's limit of 15)
    private static final int NO_BLOCK_LIGHT_LIMIT = 15;

    private final MarginLayout marginLayout;
    private final LightLevelField field = new LightLevelField();
    private final LightLevelAtlas atlas = new LightLevelAtlas();
    private final LightLevelRenderer renderer = new LightLevelRenderer();
    private final int[] colors = new int[LightLevels.TABLE_SIZE];
    private final byte[] values = new byte[LightLevels.TABLE_SIZE];

    private boolean enabled;
    private World level;
    private int playerX;
    private int playerY;
    private int playerZ;
    private int range;
    private int labelsDrawn;

    // The legend: a title, then a row per color, worked out again when what it says changes
    private final List<String> legendText = new ArrayList<>(5);
    private final int[] legendColors = new int[4];
    private boolean legendShown;
    private boolean legendStale = true;
    private LightLevelMode legendMode;
    private LightLevelColors legendPalette;
    private boolean legendHideSafe;
    private int legendWidth;

    public LightLevelOverlay(MarginLayout marginLayout) {
        this.marginLayout = marginLayout;
    }

    /**
     * Listens for worlds loading, frames and resource reloads
     */
    public void register() {
        MinecraftForge.EVENT_BUS.register(this);
        var resources = Minecraft.getMinecraft().getResourceManager();
        if (resources instanceof IReloadableResourceManager)
            ((IReloadableResourceManager) resources).registerReloadListener((IResourceManagerReloadListener) manager -> {
                // The font, or the language, may have changed
                this.atlas.invalidate();
                this.legendStale = true;
            });
    }

    public void toggle() {
        this.setEnabled(!this.enabled);
        ModBase.log().info("Light level overlay: %s", this.enabled ? "on" : "off");
    }

    public boolean isEnabled() {
        return this.enabled;
    }

    private void setEnabled(boolean enabled) {
        this.enabled = enabled;
        if (!enabled) {
            this.field.clear();
            this.level = null;
            this.labelsDrawn = 0;
            this.legendShown = false;
        }
    }

    /**
     * Whether the overlay is on, in a world
     */
    boolean isOn() {
        return this.enabled && this.level != null;
    }

    LightLevelAtlas atlas() {
        return this.atlas;
    }

    LightLevelField field() {
        return this.field;
    }

    int[] colors() {
        return this.colors;
    }

    byte[] values() {
        return this.values;
    }

    int playerX() {
        return this.playerX;
    }

    int playerY() {
        return this.playerY;
    }

    int playerZ() {
        return this.playerZ;
    }

    int range() {
        return this.range;
    }

    int labelsDrawn() {
        return this.labelsDrawn;
    }

    void setLabelsDrawn(int count) {
        this.labelsDrawn = count;
    }

    @Override
    public void tick(Minecraft client) {
        this.legendShown = false;
        if (!this.enabled)
            return;
        EntityPlayer player = client.player;
        World current = client.world;
        if (player == null || current == null) {
            // Left the world: off, as the 26.x line turns it off on disconnecting
            if (this.level != null)
                this.setEnabled(false);
            return;
        }

        // Another dimension: nothing found in the last one applies
        if (current != this.level) {
            this.field.clear();
            this.level = current;
        }

        BlockPos pos = new BlockPos(player);
        this.playerX = pos.getX();
        this.playerY = pos.getY();
        this.playerZ = pos.getZ();
        this.range = ModOptions.lightLevel.range;
        this.field.update(current, this.playerX, this.playerY, this.playerZ, this.range);

        // A storm darkens the sky as far as EntityMob.isValidLightLevel counts it
        int skyDarken = current.isThundering() ? LightLevels.THUNDER_SKY : current.calculateSkylightSubtracted(1F);
        LightLevels.fillTables(this.colors, this.values, ModOptions.lightLevel.mode, ModOptions.lightLevel.colors,
                ModOptions.lightLevel.hideSafe, skyDarken, NO_BLOCK_LIGHT_LIMIT, ModOptions.lightLevel.spawnThreshold);

        // Out of the way of the F3 screen
        this.legendShown = ModOptions.lightLevel.showLegend && !client.gameSettings.showDebugInfo;
        if (this.legendShown)
            this.tickLegend(client, ModOptions.lightLevel.mode, ModOptions.lightLevel.colors, ModOptions.lightLevel.hideSafe);
    }

    private void tickLegend(Minecraft client, LightLevelMode mode, LightLevelColors palette, boolean hideSafe) {
        if (!this.legendStale && mode == this.legendMode && palette == this.legendPalette && hideSafe == this.legendHideSafe)
            return;
        this.legendStale = false;
        this.legendMode = mode;
        this.legendPalette = palette;
        this.legendHideSafe = hideSafe;

        var font = client.fontRenderer;
        this.legendText.clear();
        var title = Localization.format("dshuds.text.lightLevel.legend.title",
                Localization.loadString("dshuds.text.lightLevel.legend.mode." + mode.name()));
        this.legendText.add(title);
        this.legendWidth = font.getStringWidth(title);

        var kinds = LightLevels.legendKinds(hideSafe);
        for (int i = 0; i < kinds.length; i++) {
            var text = Localization.loadString("dshuds.text.lightLevel.legend." + kinds[i].name());
            this.legendText.add(text);
            this.legendColors[i] = LightLevels.color(kinds[i], palette, false);
            this.legendWidth = Math.max(this.legendWidth, SWATCH_SIZE + SWATCH_GAP + font.getStringWidth(text));
        }
    }

    @Override
    public void render(ScaledResolution resolution, float partialTick) {
        // The numbers themselves are drawn in the world
        if (this.legendShown && this.enabled)
            this.renderLegend(resolution);
    }

    private void renderLegend(ScaledResolution resolution) {
        var font = Minecraft.getMinecraft().fontRenderer;
        int lineHeight = font.FONT_HEIGHT;
        int width = this.legendWidth + 2 * LEGEND_PADDING;
        int height = this.legendText.size() * lineHeight + 2 * LEGEND_PADDING - 1;
        int guiWidth = resolution.getScaledWidth();
        int guiHeight = resolution.getScaledHeight();

        int right = guiWidth - EDGE_GAP;
        int left = right - width;
        int bottom = guiHeight - EDGE_GAP;
        // Above the compass and watch if they are in this corner; above the hot bar if it reaches under the legend
        float reach = this.marginLayout.bottomRightReach(ModOptions.compassAndClock.marginPosition);
        if (reach > 0F)
            bottom = guiHeight - Math.round(reach) - EDGE_GAP;
        if (left < guiWidth / 2 + HOT_BAR_HALF_WIDTH + EDGE_GAP)
            bottom = Math.min(bottom, guiHeight - HOT_BAR_CLEARANCE);
        int top = bottom - height;

        Gui.drawRect(left, top, right, bottom, LEGEND_BACKGROUND);
        int x = left + LEGEND_PADDING;
        int y = top + LEGEND_PADDING;
        font.drawString(this.legendText.get(0), x, y, LEGEND_TEXT, false);
        for (int i = 1; i < this.legendText.size(); i++) {
            y += lineHeight;
            // A swatch with a dark edge, as the numbers have; as tall as a capital letter, so level with the text
            int swatchTop = y;
            Gui.drawRect(x, swatchTop, x + SWATCH_SIZE, swatchTop + SWATCH_SIZE, 0xFF000000);
            Gui.drawRect(x + 1, swatchTop + 1, x + SWATCH_SIZE - 1, swatchTop + SWATCH_SIZE - 1, this.legendColors[i - 1]);
            font.drawString(this.legendText.get(i), x + SWATCH_SIZE + SWATCH_GAP, y, LEGEND_TEXT, false);
        }
    }

    @SubscribeEvent
    public void renderTick(TickEvent.RenderTickEvent event) {
        // The numbers are drawn into their texture before the frame, outside the world's drawing
        if (event.phase == TickEvent.Phase.START && this.isOn())
            this.atlas.refresh();
    }

    @SubscribeEvent
    public void renderWorld(RenderWorldLastEvent event) {
        if (!this.isOn())
            return;
        try {
            this.renderer.render(this, event.getPartialTicks());
        } catch (VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable t) {
            // Off, rather than failing each frame
            this.setEnabled(false);
            ModBase.log().error("Light level overlay failed drawing, turned off", t);
        }
    }

    @SubscribeEvent
    public void worldLoad(WorldEvent.Load event) {
        if (event.getWorld().isRemote)
            event.getWorld().addEventListener(new Listener(event.getWorld()));
    }

    private boolean isPlayerWorld(World world) {
        var mc = Minecraft.getMinecraft();
        return this.enabled && world == mc.world && world == this.level && mc.isCallingFromMinecraftThread();
    }

    /**
     * Passes a client world's block, light and chunk changes on to the field
     */
    private final class Listener implements IWorldEventListener {
        private final World world;

        Listener(World world) {
            this.world = world;
        }

        @Override
        public void notifyBlockUpdate(@Nonnull World worldIn, @Nonnull BlockPos pos, @Nonnull IBlockState oldState,
                                      @Nonnull IBlockState newState, int flags) {
            if (isPlayerWorld(worldIn))
                field.blockChanged(pos.getX(), pos.getY(), pos.getZ());
        }

        @Override
        public void notifyLightSet(@Nonnull BlockPos pos) {
            if (isPlayerWorld(this.world))
                field.lightChanged(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4);
        }

        @Override
        public void markBlockRangeForRenderUpdate(int x1, int y1, int z1, int x2, int y2, int z2) {
            // A chunk's arrival (the whole chunk), and changes over many blocks
            if (isPlayerWorld(this.world))
                field.blocksChanged(x1, MathHelper.clamp(y1, 0, 255), z1, x2, MathHelper.clamp(y2, 0, 255), z2);
        }

        @Override
        public void playSoundToAllNearExcept(@Nullable EntityPlayer player, @Nonnull SoundEvent soundIn, @Nonnull SoundCategory category,
                                             double x, double y, double z, float volume, float pitch) {
        }

        @Override
        public void playRecord(@Nonnull SoundEvent soundIn, @Nonnull BlockPos pos) {
        }

        @Override
        public void spawnParticle(int particleID, boolean ignoreRange, double x, double y, double z, double xSpeed,
                                  double ySpeed, double zSpeed, @Nonnull int... parameters) {
        }

        @Override
        public void spawnParticle(int id, boolean ignoreRange, boolean minimiseParticleLevel, double x, double y, double z,
                                  double xSpeed, double ySpeed, double zSpeed, @Nonnull int... parameters) {
        }

        @Override
        public void onEntityAdded(@Nonnull Entity entityIn) {
        }

        @Override
        public void onEntityRemoved(@Nonnull Entity entityIn) {
        }

        @Override
        public void broadcastSound(int soundID, @Nonnull BlockPos pos, int data) {
        }

        @Override
        public void playEvent(@Nullable EntityPlayer player, int type, @Nonnull BlockPos blockPosIn, int data) {
        }

        @Override
        public void sendBlockBreakProgress(int breakerId, @Nonnull BlockPos pos, int progress) {
        }
    }
}
