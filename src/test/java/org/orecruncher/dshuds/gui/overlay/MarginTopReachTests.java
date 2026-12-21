// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

package org.orecruncher.dshuds.gui.overlay;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.orecruncher.dshuds.config.MarginPosition;

/**
 * How far down the compass and watch reach where the potion HUD's panel would cross them: this line's own, as the
 * 26.x line has no potion HUD
 */
public class MarginTopReachTests {

    private static final float GUI_WIDTH = 400F;
    private static final float BELOW = MarginLayout.EDGE_GAP + MarginLayout.ITEM_GAP;

    private static MarginLayout layout() {
        var layout = new MarginLayout();
        layout.setCompass(40F, 20F);
        layout.setWatch(30F, 30F);
        return layout;
    }

    @Test
    void stackedInTheSameCornerPushesThePanelDown() {
        // One above the other: 20 + gap + 30
        float stacked = 20F + MarginLayout.ITEM_GAP + 30F;
        assertEquals(BELOW + stacked, layout().topReachOver(MarginPosition.TOP_LEFT, GUI_WIDTH, 0F, 140F));
        assertEquals(BELOW + stacked, layout().topReachOver(MarginPosition.TOP_RIGHT, GUI_WIDTH, 260F, 400F));
    }

    @Test
    void theOtherCornerOrTheBottomIsClear() {
        assertEquals(0F, layout().topReachOver(MarginPosition.TOP_RIGHT, GUI_WIDTH, 0F, 140F));
        assertEquals(0F, layout().topReachOver(MarginPosition.TOP_LEFT, GUI_WIDTH, 260F, 400F));
        assertEquals(0F, layout().topReachOver(MarginPosition.BOTTOM_LEFT, GUI_WIDTH, 0F, 140F));
        assertEquals(0F, layout().topReachOver(MarginPosition.LEFT, GUI_WIDTH, 0F, 140F));
    }

    @Test
    void sideBySideAtTheTopCenterReachesAWidePanel() {
        // 40 + gap + 30 wide, centered: 162 to 238; 30 high
        var position = MarginPosition.TOP;
        assertEquals(BELOW + 30F, layout().topReachOver(position, GUI_WIDTH, 100F, 240F));
        assertEquals(0F, layout().topReachOver(position, GUI_WIDTH, 0F, 140F));
    }

    @Test
    void nothingShownReachesNothing() {
        var layout = new MarginLayout();
        assertEquals(0F, layout.topReachOver(MarginPosition.TOP_LEFT, GUI_WIDTH, 0F, 140F));
    }
}
