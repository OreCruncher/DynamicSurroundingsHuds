// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

// 26.x source: common/src/main/java/org/orecruncher/dsurround/gui/overlay/lightlevel/LightLevelRenderer.java @ 9c13f29c0b

package org.orecruncher.dshuds.gui.overlay.lightlevel;

import org.lwjgl.opengl.GL11;
import org.orecruncher.lib.gfx.OpenGlState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.culling.ClippingHelperImpl;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.EnumFacing;

/**
 * Draws {@link LightLevelOverlay}'s numbers in the world: a quad per block from the number's cell in
 * {@link LightLevelAtlas}, lying flat on the block and turned to read upright for the camera's heading, tinted by
 * the block's color. Sections out of view are skipped whole. The quads are opaque but for the soft edges of some
 * fonts, nudged toward the camera by a polygon offset (as the 26.x line's text render type does) rather than lifted
 * off the block.
 * <p>
 * Drawn at the end of the world's drawing (Forge's RenderWorldLastEvent, through the overlay), in one batch, with the
 * lightmap off so they show at full brightness. Without an atlas (framebuffers not safe, OptiFine's case) each number
 * is drawn with the font instead, with a dark shadow, as the old light level HUD did.
 */
final class LightLevelRenderer {

    // Space between the label and the block's edge, in blocks
    private static final float INSET = 0.1F;
    // Above the block's top, in blocks: little enough not to show, enough with the offset not to flicker into it
    private static final float LIFT = 1F / 256F;
    private static final float CELL = 1F / LightLevelAtlas.CELLS;
    // The font's numbers are about 11 pixels wide: 0.6 of a block
    private static final float FONT_SCALE = 0.055F;

    // Corners of a label in the order drawn, counter-clockwise seen from above: north west, south west, south
    // east, north east (LightLevels.cellCorner numbers them clockwise from north west)
    private static final int[] DRAW_ORDER = {0, 3, 2, 1};
    private static final float[] CORNER_U = new float[4];
    private static final float[] CORNER_V = new float[4];

    private Frustum frustum;

    /**
     * Draws the numbers if the overlay is on. The camera is at the viewer's position, partway through the tick.
     */
    void render(LightLevelOverlay overlay, float partialTick) {
        if (!overlay.isOn())
            return;
        var mc = Minecraft.getMinecraft();
        var viewer = mc.getRenderViewEntity();
        if (viewer == null)
            return;

        var manager = mc.getRenderManager();
        double camX = manager.viewerPosX, camY = manager.viewerPosY, camZ = manager.viewerPosZ;
        // Worked out now, from the camera's matrices: vanilla's clipping helper is one shared instance, worked out
        // again by whoever asks for it, and a mod drawing with matrices of its own (Malisis Doors' Hi-tech door, #4)
        // left it set for those, so whole sections were culled while the door was in view
        this.frustum = new Frustum(ClippingHelperImpl.getInstance());
        this.frustum.setPosition(camX, camY, camZ);

        float yaw = viewer.prevRotationYaw + (viewer.rotationYaw - viewer.prevRotationYaw) * partialTick;
        // Looking back at the player from the front, the camera faces the other way
        if (mc.gameSettings.thirdPersonView == 2)
            yaw += 180F;
        var heading = EnumFacing.fromAngle(yaw);

        var glState = OpenGlState.push();
        try {
            GlStateManager.disableLighting();
            mc.entityRenderer.disableLightmap();
            GlStateManager.enableTexture2D();
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                    GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                    GlStateManager.DestFactor.ZERO);
            GlStateManager.enableAlpha();
            GlStateManager.enableDepth();
            GlStateManager.depthFunc(GL11.GL_LEQUAL);
            GlStateManager.depthMask(false);
            GlStateManager.disableCull();
            GlStateManager.enablePolygonOffset();
            GlStateManager.doPolygonOffset(-1F, -10F);
            GlStateManager.color(1F, 1F, 1F, 1F);

            int drawn;
            if (overlay.atlas().isReady())
                drawn = this.drawQuads(overlay, heading, camX, camY, camZ);
            else
                drawn = this.drawText(overlay, heading, camX, camY, camZ);
            overlay.setLabelsDrawn(drawn);
        } finally {
            GlStateManager.doPolygonOffset(0F, 0F);
            GlStateManager.disablePolygonOffset();
            GlStateManager.enableCull();
            GlStateManager.depthMask(true);
            // The lightmap stays off, as vanilla left it for this event: turned back on, the HUD drew through it
            // (darker at night) wherever the hand's drawing doesn't turn it off again (third person, F1, sleeping)
            OpenGlState.pop(glState);
        }
    }

    private int drawQuads(LightLevelOverlay overlay, EnumFacing heading, double camX, double camY, double camZ) {
        int turns = LightLevels.quarterTurns(heading.getHorizontalIndex());
        for (int corner = 0; corner < 4; corner++) {
            int cell = LightLevels.cellCorner(DRAW_ORDER[corner], turns);
            CORNER_U[corner] = cell == 1 || cell == 2 ? CELL : 0F;
            CORNER_V[corner] = cell >= 2 ? CELL : 0F;
        }

        overlay.atlas().bind();
        var tessellator = Tessellator.getInstance();
        var buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        var colors = overlay.colors();
        var values = overlay.values();
        int px = overlay.playerX(), py = overlay.playerY(), pz = overlay.playerZ(), range = overlay.range();
        int minY = py - range, maxY = py + LightLevelField.RANGE_UP;
        int[] drawn = {0};

        try {
            overlay.field().forEachSection(section -> {
                if (section.count == 0 || !this.frustum.isBoundingBoxInFrustum(section.bounds))
                    return;
                int baseX = section.x << 4, baseY = section.y << 4, baseZ = section.z << 4;
                for (int i = 0; i < section.count; i++) {
                    int entry = section.entries[i];
                    int index = LightLevels.tableIndex(entry);
                    int color = colors[index];
                    if (color == 0)
                        continue;
                    // The range is a box around the player; the sections only roughly cover it
                    int x = baseX + LightLevels.localX(entry);
                    int y = baseY + LightLevels.localY(entry);
                    int z = baseZ + LightLevels.localZ(entry);
                    if (Math.abs(x - px) > range || Math.abs(z - pz) > range || y < minY || y > maxY)
                        continue;

                    int value = values[index];
                    float u = LightLevelAtlas.cellU(value);
                    float v = LightLevelAtlas.cellV(value);
                    double top = y + LightLevels.height(entry) + LIFT - camY;
                    double x0 = x + INSET - camX, x1 = x + 1 - INSET - camX;
                    double z0 = z + INSET - camZ, z1 = z + 1 - INSET - camZ;
                    int r = (color >> 16) & 0xFF, g = (color >> 8) & 0xFF, b = color & 0xFF;
                    buffer.pos(x0, top, z0).tex(u + CORNER_U[0], LightLevelAtlas.sampledV(v + CORNER_V[0])).color(r, g, b, 255).endVertex();
                    buffer.pos(x0, top, z1).tex(u + CORNER_U[1], LightLevelAtlas.sampledV(v + CORNER_V[1])).color(r, g, b, 255).endVertex();
                    buffer.pos(x1, top, z1).tex(u + CORNER_U[2], LightLevelAtlas.sampledV(v + CORNER_V[2])).color(r, g, b, 255).endVertex();
                    buffer.pos(x1, top, z0).tex(u + CORNER_U[3], LightLevelAtlas.sampledV(v + CORNER_V[3])).color(r, g, b, 255).endVertex();
                    drawn[0]++;
                }
            });
        } finally {
            // Finished even if a section threw, or vanilla's next draw fails "Already building!"
            tessellator.draw();
        }
        return drawn[0];
    }

    private int drawText(LightLevelOverlay overlay, EnumFacing heading, double camX, double camY, double camZ) {
        var font = Minecraft.getMinecraft().fontRenderer;
        // Laid flat, the top of the number away from the camera
        float turn = 180F - heading.getHorizontalAngle();
        var colors = overlay.colors();
        var values = overlay.values();
        int px = overlay.playerX(), py = overlay.playerY(), pz = overlay.playerZ(), range = overlay.range();
        int minY = py - range, maxY = py + LightLevelField.RANGE_UP;
        int[] drawn = {0};

        overlay.field().forEachSection(section -> {
            if (section.count == 0 || !this.frustum.isBoundingBoxInFrustum(section.bounds))
                return;
            int baseX = section.x << 4, baseY = section.y << 4, baseZ = section.z << 4;
            for (int i = 0; i < section.count; i++) {
                int entry = section.entries[i];
                int index = LightLevels.tableIndex(entry);
                int color = colors[index];
                if (color == 0)
                    continue;
                int x = baseX + LightLevels.localX(entry);
                int y = baseY + LightLevels.localY(entry);
                int z = baseZ + LightLevels.localZ(entry);
                if (Math.abs(x - px) > range || Math.abs(z - pz) > range || y < minY || y > maxY)
                    continue;

                var text = Integer.toString(values[index]);
                GlStateManager.pushMatrix();
                GlStateManager.translate(x + 0.5D - camX, y + LightLevels.height(entry) + LIFT - camY, z + 0.5D - camZ);
                GlStateManager.rotate(turn, 0F, 1F, 0F);
                GlStateManager.rotate(90F, 1F, 0F, 0F);
                GlStateManager.scale(FONT_SCALE, FONT_SCALE, FONT_SCALE);
                float left = -(font.getStringWidth(text) - 1) / 2F;
                float top = -(font.FONT_HEIGHT - 1) / 2F;
                font.drawString(text, left + 0.6F, top + 0.6F, 0xFF000000, false);
                GlStateManager.translate(0F, 0F, -0.01F);
                font.drawString(text, left, top, color, false);
                GlStateManager.popMatrix();
                drawn[0]++;
            }
        });
        return drawn[0];
    }
}
