// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

// 26.x source: common/src/main/java/org/orecruncher/dsurround/gui/overlay/MarginLayout.java @ 9c13f29c0b

package org.orecruncher.dshuds.gui.overlay;

import java.util.function.Predicate;

import org.orecruncher.dshuds.config.MarginPosition;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;

/**
 * Places the compass and pocket watch in a side or corner of the screen, when they are shown there rather than
 * above the crosshair. Together they sit side by side (top and bottom center) or one above the other (the sides
 * and corners), compass first. Each overlay reports its size as it ticks (0 when not in the margin) and asks for
 * its center as it renders.
 */
public final class MarginLayout {

    // Space between the screen's edge and the display, and between the compass and the watch
    static final float EDGE_GAP = 6F;
    static final float ITEM_GAP = 6F;
    // Bottom center sits above the hot bar and the health, armor and food bars
    static final float HOT_BAR_CLEARANCE = 60F;

    private float compassWidth;
    private float compassHeight;
    private float watchWidth;
    private float watchHeight;

    void setCompass(float width, float height) {
        this.compassWidth = width;
        this.compassHeight = height;
    }

    void setWatch(float width, float height) {
        this.watchWidth = width;
        this.watchHeight = height;
    }

    /**
     * How far up from the bottom of the screen the compass and watch reach when they are shown in the bottom right
     * corner, the gap to the edge included; 0 when they aren't shown there
     */
    public float bottomRightReach(MarginPosition position) {
        if (position != MarginPosition.BOTTOM_RIGHT || (this.compassWidth <= 0F && this.watchWidth <= 0F))
            return 0F;
        float gap = this.compassWidth > 0 && this.watchWidth > 0 ? ITEM_GAP : 0F;
        return EDGE_GAP + this.compassHeight + gap + this.watchHeight;
    }

    /**
     * How far down from the top of the screen the compass and watch reach when they are shown in the top left corner,
     * the gap to the edge included; 0 when they aren't shown there
     */
    float topLeftReach(MarginPosition position) {
        if (position != MarginPosition.TOP_LEFT || (this.compassWidth <= 0F && this.watchWidth <= 0F))
            return 0F;
        float gap = this.compassWidth > 0 && this.watchWidth > 0 ? ITEM_GAP : 0F;
        return EDGE_GAP + this.compassHeight + gap + this.watchHeight;
    }

    /**
     * How far down from the top of the screen the compass and watch reach, the gap below them included, where they are
     * shown along the top and cross the span from left to right; 0 where they don't. This line's own, for its potion
     * HUD, which the 26.x line hasn't.
     */
    float topReachOver(MarginPosition position, float guiWidth, float left, float right) {
        if (position.vertical() != -1 || (this.compassWidth <= 0F && this.watchWidth <= 0F))
            return 0F;
        float gap = this.compassWidth > 0 && this.watchWidth > 0 ? ITEM_GAP : 0F;
        boolean sideBySide = position.sideBySide();
        float groupWidth = sideBySide ? this.compassWidth + gap + this.watchWidth : Math.max(this.compassWidth, this.watchWidth);
        float groupHeight = sideBySide ? Math.max(this.compassHeight, this.watchHeight) : this.compassHeight + gap + this.watchHeight;
        float groupLeft = switch (position.horizontal()) {
            case -1 -> EDGE_GAP;
            case 1 -> guiWidth - EDGE_GAP - groupWidth;
            default -> (guiWidth - groupWidth) / 2F;
        };
        if (right <= groupLeft || left >= groupLeft + groupWidth)
            return 0F;
        return EDGE_GAP + groupHeight + ITEM_GAP;
    }

    Placement place(MarginPosition position, float guiWidth, float guiHeight) {
        return place(position, guiWidth, guiHeight, this.compassWidth, this.compassHeight, this.watchWidth, this.watchHeight);
    }

    /**
     * The centers of the compass and the watch, in GUI pixels. A width of 0 means that one isn't shown.
     */
    static Placement place(MarginPosition position, float guiWidth, float guiHeight,
                           float compassWidth, float compassHeight, float watchWidth, float watchHeight) {
        float gap = compassWidth > 0 && watchWidth > 0 ? ITEM_GAP : 0F;
        boolean sideBySide = position.sideBySide();
        float groupWidth = sideBySide ? compassWidth + gap + watchWidth : Math.max(compassWidth, watchWidth);
        float groupHeight = sideBySide ? Math.max(compassHeight, watchHeight) : compassHeight + gap + watchHeight;

        float left = switch (position.horizontal()) {
            case -1 -> EDGE_GAP;
            case 1 -> guiWidth - EDGE_GAP - groupWidth;
            default -> (guiWidth - groupWidth) / 2F;
        };
        float top = switch (position.vertical()) {
            case -1 -> EDGE_GAP;
            case 1 -> guiHeight - (sideBySide ? HOT_BAR_CLEARANCE : EDGE_GAP) - groupHeight;
            default -> (guiHeight - groupHeight) / 2F;
        };

        if (sideBySide) {
            float y = top + groupHeight / 2F;
            return new Placement(left + compassWidth / 2F, y, left + compassWidth + gap + watchWidth / 2F, y);
        }

        // One above the other, each against the edge of the screen it is beside
        return new Placement(
                alignInColumn(position, left, groupWidth, compassWidth), top + compassHeight / 2F,
                alignInColumn(position, left, groupWidth, watchWidth), top + compassHeight + gap + watchHeight / 2F);
    }

    private static float alignInColumn(MarginPosition position, float left, float columnWidth, float width) {
        return switch (position.horizontal()) {
            case -1 -> left + width / 2F;
            case 1 -> left + columnWidth - width / 2F;
            default -> left + columnWidth / 2F;
        };
    }

    /**
     * Whether something matching is in the hot bar or the off hand
     */
    static boolean carries(EntityPlayer player, Predicate<ItemStack> matches) {
        var inventory = player.inventory;
        for (int slot = 0; slot < InventoryPlayer.getHotbarSize(); slot++)
            if (matches.test(inventory.getStackInSlot(slot)))
                return true;
        return matches.test(player.getHeldItemOffhand());
    }

    // A record on the 26.x line; Jabel can't make records for Java 8
    static final class Placement {
        private final float compassX, compassY, watchX, watchY;

        Placement(float compassX, float compassY, float watchX, float watchY) {
            this.compassX = compassX;
            this.compassY = compassY;
            this.watchX = watchX;
            this.watchY = watchY;
        }

        float compassX() {
            return this.compassX;
        }

        float compassY() {
            return this.compassY;
        }

        float watchX() {
            return this.watchX;
        }

        float watchY() {
            return this.watchY;
        }
    }
}
