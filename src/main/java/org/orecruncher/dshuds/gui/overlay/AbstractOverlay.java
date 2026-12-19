// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

// 26.x source: common/src/main/java/org/orecruncher/dsurround/gui/overlay/AbstractOverlay.java @ 9c13f29c0b

package org.orecruncher.dshuds.gui.overlay;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Something drawn over the game (OverlayManager): worked out as the client ticks, drawn each frame. The GUI's size
 * comes as 1.12.2's ScaledResolution, where 26.x's drawing context carries it.
 */
@SideOnly(Side.CLIENT)
public abstract class AbstractOverlay {

    public AbstractOverlay() {

    }

    public abstract void render(ScaledResolution resolution, float partialTick);

    public void tick(Minecraft client) {

    }

}
