// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

package org.orecruncher.dshuds.gui.overlay;

import org.lwjgl.opengl.GL11;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.client.config.GuiUtils;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * What the 26.x line's GUI drawing context does for the overlays, on 1.12.2's fixed function pipeline: a textured
 * rectangle at fractional positions from part of a texture (its blit), blended as its textured GUI pipeline is, and
 * vanilla's tooltip box.
 */
@SideOnly(Side.CLIENT)
final class GuiDraw {

    private GuiDraw() {
    }

    /**
     * Sets up for drawing textures in the GUI: blended, as the 26.x line's textured GUI pipeline, untinted
     */
    static void begin(ResourceLocation texture) {
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        GlStateManager.enableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO);
        GlStateManager.disableAlpha();
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    // Blend is left on, as Forge leaves it after the HUD (GuiIngameForge): turned off, other mods' translucent drawing
    // after ours came out opaque while the compass or watch showed
    static void end() {
        GlStateManager.enableAlpha();
    }

    /**
     * Draws part of a texture, the part at u, v as wide and high as drawn
     */
    static void blit(float x, float y, float u, float v, float width, float height, int textureWidth, int textureHeight) {
        blit(x, y, u, v, width, height, width, height, textureWidth, textureHeight);
    }

    /**
     * Draws part of a texture (uWidth by vHeight at u, v, in texture pixels) stretched over width by height at x, y,
     * as the 26.x line's blit with a region
     */
    static void blit(float x, float y, float u, float v, float width, float height, float uWidth, float vHeight,
                     int textureWidth, int textureHeight) {
        float u0 = u / textureWidth, u1 = (u + uWidth) / textureWidth;
        float v0 = v / textureHeight, v1 = (v + vHeight) / textureHeight;
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        buffer.pos(x, y + height, 0).tex(u0, v1).endVertex();
        buffer.pos(x + width, y + height, 0).tex(u1, v1).endVertex();
        buffer.pos(x + width, y, 0).tex(u1, v0).endVertex();
        buffer.pos(x, y, 0).tex(u0, v0).endVertex();
        tessellator.draw();
    }

    /**
     * Vanilla's tooltip box around a width by height area at x, y (GuiUtils.drawHoveringText's), at the GUI's own
     * depth rather than over everything
     */
    static void tooltipBackground(int x, int y, int width, int height) {
        final int z = 0;
        final int background = 0xF0100010;
        final int borderStart = 0x505000FF;
        final int borderEnd = (borderStart & 0xFEFEFE) >> 1 | borderStart & 0xFF000000;
        GuiUtils.drawGradientRect(z, x - 3, y - 4, x + width + 3, y - 3, background, background);
        GuiUtils.drawGradientRect(z, x - 3, y + height + 3, x + width + 3, y + height + 4, background, background);
        GuiUtils.drawGradientRect(z, x - 3, y - 3, x + width + 3, y + height + 3, background, background);
        GuiUtils.drawGradientRect(z, x - 4, y - 3, x - 3, y + height + 3, background, background);
        GuiUtils.drawGradientRect(z, x + width + 3, y - 3, x + width + 4, y + height + 3, background, background);
        GuiUtils.drawGradientRect(z, x - 3, y - 3 + 1, x - 3 + 1, y + height + 3 - 1, borderStart, borderEnd);
        GuiUtils.drawGradientRect(z, x + width + 2, y - 3 + 1, x + width + 3, y + height + 3 - 1, borderStart, borderEnd);
        GuiUtils.drawGradientRect(z, x - 3, y - 3, x + width + 3, y - 3 + 1, borderStart, borderStart);
        GuiUtils.drawGradientRect(z, x - 3, y + height + 2, x + width + 3, y + height + 3, borderEnd, borderEnd);
    }
}
