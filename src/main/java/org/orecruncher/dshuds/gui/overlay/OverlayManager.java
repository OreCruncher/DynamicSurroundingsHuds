// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

// 26.x source: common/src/main/java/org/orecruncher/dsurround/gui/overlay/OverlayManager.java @ 9c13f29c0b

package org.orecruncher.dshuds.gui.overlay;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.orecruncher.dshuds.ModBase;
import org.orecruncher.dshuds.gui.overlay.lightlevel.LightLevelOverlay;

import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * The overlays, ticked with the client and drawn after the game's HUD (Forge's RenderGameOverlayEvent, the whole HUD
 * drawn: hidden with it, as F1 hides it). Each runs guarded, so one that throws (often over a mod's block or item)
 * costs only itself instead of the overlays after it, or the game. The potion HUD stands in for vanilla's potion
 * icons, so it draws in their place (PotionHud).
 */
@SideOnly(Side.CLIENT)
public final class OverlayManager {

    private static OverlayManager instance;

    private final MarginLayout marginLayout = new MarginLayout();
    private final CompassOverlay compass = new CompassOverlay(this.marginLayout);
    private final ClockOverlay clock = new ClockOverlay(this.compass, this.marginLayout);
    private final LightLevelOverlay lightLevels = new LightLevelOverlay(this.marginLayout);
    private final PotionHud potions = new PotionHud();
    private final List<AbstractOverlay> overlays = Arrays.asList(this.compass, this.clock, this.lightLevels);
    // Each overlay's first failure, ticking or drawing, is logged; later ones are dropped
    private final Set<String> failures = new HashSet<>();

    private OverlayManager() {
    }

    public static void initialize() {
        if (instance == null) {
            instance = new OverlayManager();
            MinecraftForge.EVENT_BUS.register(instance);
            MinecraftForge.EVENT_BUS.register(instance.potions);
            instance.lightLevels.register();
        }
    }

    public static OverlayManager instance() {
        return instance;
    }

    MarginLayout margin() {
        return this.marginLayout;
    }

    public LightLevelOverlay lightLevels() {
        return this.lightLevels;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public void render(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL)
            return;
        var partialTick = event.getPartialTicks();
        for (var overlay : this.overlays)
            this.guarded(overlay, "drawing", () -> overlay.render(event.getResolution(), partialTick));
    }

    @SubscribeEvent
    public void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END)
            return;
        var client = Minecraft.getMinecraft();
        for (var overlay : this.overlays)
            this.guarded(overlay, "ticking", () -> overlay.tick(client));
        this.guarded(this.potions, "ticking", () -> this.potions.tick(client));
    }

    /**
     * Runs an overlay's part, so one that throws costs only itself
     */
    void guarded(Object overlay, String doing, Runnable work) {
        try {
            work.run();
        } catch (VirtualMachineError fatal) {
            throw fatal;
        } catch (Throwable t) {
            var name = overlay.getClass().getSimpleName();
            if (this.failures.add(name + " " + doing))
                ModBase.log().error(String.format("%s failed %s (logged once)", name, doing), t);
        }
    }

}
