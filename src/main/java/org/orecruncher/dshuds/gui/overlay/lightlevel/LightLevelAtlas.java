// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

// 26.x source: common/src/main/java/org/orecruncher/dsurround/gui/overlay/lightlevel/LightLevelAtlas.java @ 9c13f29c0b

package org.orecruncher.dshuds.gui.overlay.lightlevel;

import org.orecruncher.dshuds.ModBase;
import org.orecruncher.lib.gfx.GeneratedTexture;
import org.orecruncher.lib.gfx.OpenGlUtil;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;

/**
 * The numbers 0 to 15, drawn once with the game's font into a texture, a 4 by 4 grid of cells: each a white number
 * with a black outline, on clear. The overlay draws a label as one quad from its cell, tinted by vertex color, rather
 * than as a quad per character of text. Drawn again after resources reload, so a resource pack's font shows, and when
 * the font switches to or from Unicode.
 * <p>
 * Drawn through OreLib's GeneratedTexture: into a framebuffer of its own, then copied into a dynamic texture. Where
 * framebuffers aren't safe (OptiFine, or switched off) there is no atlas, and the renderer draws the numbers with the
 * font instead, as the old light level HUD did. Everything here runs on the client thread.
 */
final class LightLevelAtlas {

    static final int CELLS = 4;
    static final int CELL_SIZE = 64;
    static final int SIZE = CELLS * CELL_SIZE;
    // Space left around a number in its cell, in texture pixels, so neighbors never bleed into it
    private static final int CELL_PADDING = 4;
    private static final int BLACK = 0xFF000000;
    private static final int WHITE = 0xFFFFFFFF;

    private Texture texture;
    private boolean drawn;
    private boolean stale = true;
    private boolean failed;
    private boolean unicodeFont;

    /**
     * The fonts have changed: draw the numbers again when next asked
     */
    void invalidate() {
        this.stale = true;
        this.failed = false;
    }

    /**
     * Whether the texture can be drawn from
     */
    boolean isReady() {
        return this.drawn;
    }

    /**
     * Whether the numbers can be drawn into a texture at all: framebuffers safe to use
     */
    static boolean isSupported() {
        return OpenGlUtil.areFrameBuffersSafe();
    }

    void bind() {
        this.texture.bindTexture();
    }

    /**
     * Draws the numbers if the font has changed since they were last drawn. Called on the client thread, outside
     * the world's drawing.
     */
    void refresh() {
        var font = Minecraft.getMinecraft().fontRenderer;
        boolean unicode = font.getUnicodeFlag();
        if (unicode != this.unicodeFont) {
            this.unicodeFont = unicode;
            this.invalidate();
        }
        if (!this.stale || this.failed)
            return;
        this.stale = false;

        if (!isSupported()) {
            this.failed = true;
            this.drawn = false;
            return;
        }

        try {
            if (this.texture == null)
                this.texture = new Texture();
            // OreLib's drawing caught what failed and took the texture as drawn, blank: the labels were invisible,
            // never falling back to the font. It says now
            this.drawn = this.texture.tryUpdateTexture();
            if (!this.drawn)
                this.failed = true;
        } catch (VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable t) {
            // Tried again only after the next reload
            this.failed = true;
            this.drawn = false;
            ModBase.log().error("Unable to draw the light level numbers", t);
        }
    }

    /**
     * The left of a number's cell, as a fraction of the texture
     */
    static float cellU(int value) {
        return (value & (CELLS - 1)) / (float) CELLS;
    }

    /**
     * The top of a number's cell, as a fraction of the texture
     */
    static float cellV(int value) {
        int row = value / CELLS;
        return row / (float) CELLS;
    }

    /**
     * A texture coordinate down the atlas as drawn (0 at the top of the first row of cells) as it is sampled. The
     * framebuffer is read back bottom row first into a texture stored top row first, so the first row of cells is at
     * the far end.
     */
    static float sampledV(float v) {
        return 1F - v;
    }

    /**
     * The whole number of texture pixels per font pixel that fits the widest number, outline and all, in a cell
     */
    static int fitScale(int widestText, int lineHeight) {
        int room = CELL_SIZE - 2 * CELL_PADDING;
        // The outline adds a pixel either side
        int scale = Math.min(room / (widestText + 2), room / (lineHeight + 2));
        return Math.max(1, scale);
    }

    private static final class Texture extends GeneratedTexture {

        Texture() {
            super("dshuds_light_levels", SIZE, SIZE);
        }

        @Override
        public void render() {
            var font = Minecraft.getMinecraft().fontRenderer;
            int widest = 0;
            for (int i = 0; i < 16; i++)
                widest = Math.max(widest, font.getStringWidth(Integer.toString(i)));
            int scale = fitScale(widest, font.FONT_HEIGHT);

            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);

            // The outlines first: the number in black, a font pixel off each way; then the numbers in white over them
            for (int i = 0; i < 16; i++)
                for (int dx = -1; dx <= 1; dx++)
                    for (int dy = -1; dy <= 1; dy++)
                        if (dx != 0 || dy != 0)
                            drawNumber(font, i, scale, dx, dy, BLACK);
            for (int i = 0; i < 16; i++)
                drawNumber(font, i, scale, 0, 0, WHITE);
        }

        /**
         * Draws a number in its cell, centered, at the scale
         */
        private static void drawNumber(FontRenderer font, int value, int scale, int dx, int dy, int color) {
            var text = Integer.toString(value);
            // A font's width includes the space after the last character; its line height a pixel under the baseline
            float width = (font.getStringWidth(text) - 1) * scale;
            float height = (font.FONT_HEIGHT - 1) * scale;
            int column = value % CELLS;
            int row = value / CELLS;
            float x = column * CELL_SIZE + Math.round((CELL_SIZE - width) / 2F);
            float y = row * CELL_SIZE + Math.round((CELL_SIZE - height) / 2F);
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, 0F);
            GlStateManager.scale(scale, scale, 1F);
            font.drawString(text, dx, dy, color, false);
            GlStateManager.popMatrix();
        }
    }
}
