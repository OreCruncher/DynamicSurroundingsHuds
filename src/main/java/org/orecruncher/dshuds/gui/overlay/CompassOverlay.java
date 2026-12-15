// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

// 26.x source: common/src/main/java/org/orecruncher/dsurround/gui/overlay/CompassOverlay.java @ 9c13f29c0b

package org.orecruncher.dshuds.gui.overlay;

import java.util.Random;

import org.orecruncher.dshuds.ModOptions;
import org.orecruncher.dshuds.config.CompassStyle;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Shows a compass above the crosshair while a compass is held: a band that slides with the heading, or a rose
 * laid flat in front of the player that turns with it. Or, with the margin option, in a side or corner of the
 * screen while a compass is in the hot bar, the rose upright.
 * <p>
 * A compass is vanilla's (the 26.x line's compass tags hold only it); it wobbles where vanilla's does, in a
 * dimension that isn't a surface world.
 */
@SideOnly(Side.CLIENT)
public final class CompassOverlay extends AbstractOverlay {

    // Vertical offset to avoid writing over the cross-hair
    private static final int CROSSHAIR_OFFSET = 60;

    // The texture is 512x512. Each style has two rows of bands: the first half of the heading on the first, the
    // second half on the second. The rows touch and the texture is sampled smoothly (its .mcmeta), so a band is
    // read half a texel in from its top and bottom, or its neighbors show along its edges.
    private static final int TEXTURE_SIZE = 512;
    private static final int HALF_TEXTURE_SIZE = TEXTURE_SIZE / 2;
    private static final int BAND_WIDTH = 65 * 2;
    private static final int BAND_HEIGHT = 12 * 2;

    // Rose textures are 256x256, drawn at three quarters size and sampled smoothly (their .mcmeta). Tilting a rose
    // back 70 degrees under the GUI's orthographic projection only squashes it vertically, so a scale does it.
    private static final int ROSE_SIZE = 256;
    private static final float ROSE_DRAW_SCALE = 0.75F;
    private static final float ROSE_TILT = MathHelper.cos(65F * (float) (Math.PI / 180D));
    // In the margin the rose is upright, and smaller: 64 GUI pixels across at a scale of 1
    private static final float MARGIN_ROSE_DRAW_SCALE = 0.25F;
    // And the band at half size, about the width of the watch beside it
    private static final float MARGIN_BAND_DRAW_SCALE = 0.5F;

    private final MarginLayout marginLayout;
    private final CompassWobble wobbler;
    private boolean showCompass;
    private boolean inMargin;
    private boolean spinRandomly;
    private float scale;
    private CompassStyle style;

    public CompassOverlay(MarginLayout marginLayout) {
        this.marginLayout = marginLayout;
        this.wobbler = new CompassWobble();
        this.showCompass = false;
        this.style = ModOptions.compassAndClock.compassStyle;
        this.scale = ModOptions.compassAndClock.scale;
    }

    @Override
    public void tick(Minecraft client) {
        this.showCompass = false;
        this.spinRandomly = false;
        this.inMargin = ModOptions.compassAndClock.showInMargin;

        this.style = ModOptions.compassAndClock.compassStyle;
        EntityPlayer player = client.player;
        if (this.style.isShown() && player != null && client.world != null) {
            this.scale = ModOptions.compassAndClock.scale;

            if (this.inMargin) {
                // Spins unless one of the compasses carried works here
                this.showCompass = MarginLayout.carries(player, CompassOverlay::isCompass);
                this.spinRandomly = this.showCompass
                        && !MarginLayout.carries(player, stack -> isCompass(stack) && !wobbles(client.world, stack));
            } else {
                var mainHandItem = player.getHeldItemMainhand();
                var offHandItem = player.getHeldItemOffhand();

                var mainHandShow = isCompass(mainHandItem);
                var offHandShow = isCompass(offHandItem);
                this.showCompass = mainHandShow || offHandShow;
                this.spinRandomly = shouldSpin(mainHandShow, mainHandShow && wobbles(client.world, mainHandItem),
                        offHandShow, offHandShow && wobbles(client.world, offHandItem));
            }

            this.wobbler.update(client.world.getTotalWorldTime());
        }

        if (this.showCompass && this.inMargin)
            this.marginLayout.setCompass(this.width(), this.height());
        else
            this.marginLayout.setCompass(0F, 0F);
    }

    /**
     * Whether the compass band spins randomly: if a compass held in either hand is one that wobbles (in a dimension
     * where compasses wobble). Decided afresh each tick from what is held now.
     */
    static boolean shouldSpin(boolean mainHandCompass, boolean mainHandWobbles, boolean offHandCompass, boolean offHandWobbles) {
        return (mainHandCompass && mainHandWobbles) || (offHandCompass && offHandWobbles);
    }

    /**
     * Whether the compass is shown above the crosshair this tick: the pocket watch moves aside for it
     */
    public boolean isShowing() {
        return this.showCompass && !this.inMargin;
    }

    /**
     * Half the compass's width on screen, from the center of the screen
     */
    public float halfWidth() {
        return this.width() / 2F;
    }

    private float width() {
        if (!this.style.isRose())
            return BAND_WIDTH * this.bandScale();
        return ROSE_SIZE * this.scale * (this.inMargin ? MARGIN_ROSE_DRAW_SCALE : ROSE_DRAW_SCALE);
    }

    private float height() {
        return this.style.isRose() ? this.width() : BAND_HEIGHT * this.bandScale();
    }

    private float bandScale() {
        return this.inMargin ? this.scale * MARGIN_BAND_DRAW_SCALE : this.scale;
    }

    static boolean isCompass(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() == Items.COMPASS;
    }

    /**
     * Whether a compass can't find its way here: vanilla's compass spins outside a surface world
     */
    static boolean wobbles(World world, ItemStack stack) {
        return !world.provider.isSurfaceWorld() && stack.getItem() == Items.COMPASS;
    }

    @Override
    public void render(ScaledResolution resolution, float partialTick) {
        if (!this.showCompass)
            return;
        var player = Minecraft.getMinecraft().player;
        if (player == null)
            return;

        float rotation;
        if (this.spinRandomly) {
            rotation = this.wobbler.getRandomlySpinningRotation(partialTick);
        } else {
            rotation = player.prevRotationYaw + (player.rotationYaw - player.prevRotationYaw) * partialTick;
        }

        float guiWidth = (float) resolution.getScaledWidth_double();
        float guiHeight = (float) resolution.getScaledHeight_double();
        GuiDraw.begin(this.style.getTexture());
        try {
            if (this.inMargin) {
                var placement = this.marginLayout.place(ModOptions.compassAndClock.marginPosition, guiWidth, guiHeight);
                if (this.style.isRose())
                    this.renderRose(rotation, placement.compassX(), placement.compassY(), this.scale * MARGIN_ROSE_DRAW_SCALE, 1F);
                else
                    this.renderBand(rotation, placement.compassX() - this.width() / 2F, placement.compassY() - this.height() / 2F);
            } else if (this.style.isRose()) {
                // Centered where the band's center is, above the crosshair
                this.renderRose(rotation, guiWidth / 2F, (guiHeight - CROSSHAIR_OFFSET) / 2F, this.scale * ROSE_DRAW_SCALE, ROSE_TILT);
            } else {
                // Centered horizontally, above the crosshair
                this.renderBand(rotation, (guiWidth - this.width()) / 2F, (guiHeight - CROSSHAIR_OFFSET - this.height()) / 2F);
            }
        } finally {
            GuiDraw.end();
        }
    }

    private void renderBand(float rotation, float x, float y) {
        // Which part of the band to show: the heading, as a position across the texture
        int u = MathHelper.floor(((rotation * TEXTURE_SIZE) / 360F) + 0.5D) & (TEXTURE_SIZE - 1);
        float v = this.style.getSpriteNumber() * (BAND_HEIGHT * 2);
        if (u >= HALF_TEXTURE_SIZE) {
            u -= HALF_TEXTURE_SIZE;
            v += BAND_HEIGHT;
        }

        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x, y, 0F);
            GlStateManager.scale(this.bandScale(), this.bandScale(), 1F);
            GuiDraw.blit(0, 0, u, v + 0.5F, BAND_WIDTH, BAND_HEIGHT, BAND_WIDTH, BAND_HEIGHT - 1, TEXTURE_SIZE, TEXTURE_SIZE);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    private void renderRose(float rotation, float x, float y, float size, float tilt) {
        GlStateManager.pushMatrix();
        try {
            GlStateManager.translate(x, y, 0F);
            GlStateManager.scale(size, size * tilt, 1F);
            GlStateManager.rotate(roseAngle(rotation), 0F, 0F, 1F);
            GuiDraw.blit(-ROSE_SIZE / 2F, -ROSE_SIZE / 2F, 0, 0, ROSE_SIZE, ROSE_SIZE, ROSE_SIZE, ROSE_SIZE);
        } finally {
            GlStateManager.popMatrix();
        }
    }

    /**
     * How far to turn a rose, in degrees clockwise on screen, so the heading points to the top of the screen (away
     * from the player). A yaw of 0 faces south.
     */
    static float roseAngle(float yaw) {
        return -MathHelper.wrapDegrees(yaw + 180F);
    }

    /**
     * Cloned from the Minecraft compass code
     */
    static class CompassWobble {
        private static final int TICK_DELAY = 5;
        static final float MAX_DELTA_TICK = 1F / 20F;
        private final Random random = new Random();
        private float targetRotation;
        private float lastRotation;
        private float rotation;
        private float rotationStep;
        private long lastUpdateTick;
        private int tickWait;

        public float getRandomlySpinningRotation(float partialTick) {
            return (this.lastRotation + partialTick * (this.rotation - this.lastRotation)) * 360F;
        }

        public void update(long tickCount) {
            if (this.lastUpdateTick != tickCount) {
                this.updateRotation(tickCount);
            }
        }

        private void updateRotation(long tickCount) {
            this.lastUpdateTick = tickCount;
            this.lastRotation = this.rotation;

            if (this.rotation < this.targetRotation) {
                this.rotation += this.rotationStep;
                if (this.rotation > this.targetRotation) {
                    this.rotation = this.targetRotation;
                }
            } else if (this.rotation > this.targetRotation) {
                this.rotation -= this.rotationStep;
                if (this.rotation < this.targetRotation) {
                    this.rotation = this.targetRotation;
                }
            }

            // If we reached the target rotation, we need to set a new one
            // and calculate the stepping to get there.
            if (this.rotation == this.targetRotation) {
                if (this.tickWait < 0 ) {
                    this.tickWait = this.random.nextInt(TICK_DELAY);
                } else if (--this.tickWait == 0) {
                    this.targetRotation = this.random.nextFloat();
                    this.rotationStep = MAX_DELTA_TICK;
                }
            }
        }
    }
}
