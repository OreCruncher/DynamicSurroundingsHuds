/*
 * Licensed under the MIT License (MIT).
 *
 * Copyright (c) OreCruncher
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */

package org.orecruncher.dshuds.gui.overlay;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import org.orecruncher.dshuds.ModBase;
import org.orecruncher.dshuds.ModOptions;
import org.orecruncher.dshuds.config.PotionHudAnchor;
import org.orecruncher.lib.Color;
import org.orecruncher.lib.Localization;
import org.orecruncher.lib.collections.ObjectArray;

import com.google.common.collect.Ordering;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.resources.I18n;
import java.lang.reflect.Field;

import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.InventoryEffectRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraftforge.client.event.GuiContainerEvent;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
/**
 * Draws the player's potion effects in place of vanilla's icons in the top right corner: as the inventory shows them,
 * name and time left, scaled and faded, in a corner of the screen. Or hides them. This line's own, the 26.x line has
 * none.
 */
public final class PotionHud extends Gui {

	private static final Color TEXT_POTION_NAME = Color.MC_WHITE;
	private static final Color TEXT_POTION_NAME_BAD = Color.MC_RED;
	private static final Color TEXT_POTION_NAME_AMBIENT = Color.MC_GOLD;
	private static final Color TEXT_POTION_DURATION = Color.MC_GREEN;
	private static final Color TEXT_POTION_DURATION_LOW = Color.MC_RED;
	private static final Color TEXT_POTION_DURATION_LOW_DARK = Color.MC_DARKRED;

	private static class PotionInfo {

		private final PotionEffect potionEffect;
		private final Potion potion;

		private final int effectColor;
		private final String effectText;
		private final int durationColor;
		private final String durationText;

		public PotionInfo(@Nonnull final PotionEffect potion) {
			this.potionEffect = potion;
			this.potion = this.potionEffect.getPotion();

			if (this.potion.shouldRenderInvText(this.potionEffect)) {

				String s1 = Localization.format(this.potion.getName(), new Object[0]);

				final String level = levelText(this.potionEffect.getAmplifier(), I18n::hasKey,
						key -> Localization.format(key));
				if (level != null)
					s1 = s1 + " " + level;

				this.effectText = s1;
				this.effectColor = (this.potion.isBadEffect() ? TEXT_POTION_NAME_BAD
						: this.potionEffect.getIsAmbient() ? TEXT_POTION_NAME_AMBIENT : TEXT_POTION_NAME)
								.rgbWithAlpha(ModOptions.potionHud.transparency);

				final int threshold = this.potionEffect.getIsAmbient() ? 170 : 200;
				final int duration = this.potionEffect.getDuration();

				this.durationColor = (duration <= threshold
						? (((duration / 10) & 1) != 0 ? TEXT_POTION_DURATION_LOW_DARK : TEXT_POTION_DURATION_LOW)
						: TEXT_POTION_DURATION).rgbWithAlpha(ModOptions.potionHud.transparency);
				this.durationText = Potion.getPotionDurationString(this.potionEffect, 1.0F);

			} else {
				this.effectText = null;
				this.durationText = null;
				this.durationColor = -1;
				this.effectColor = -1;
			}
		}

		public PotionEffect getPotionEffect() {
			return this.potionEffect;
		}

		public Potion getPotion() {
			return this.potion;
		}

		public boolean hasStatusIcon() {
			return this.potion.hasStatusIcon();
		}

		public int getStatusIconIndex() {
			return this.potion.getStatusIconIndex();
		}

		public String getEffectText() {
			return this.effectText;
		}

		public int getEffectColor() {
			return this.effectColor;
		}

		public String getDurationText() {
			return this.durationText;
		}

		public int getDurationColor() {
			return this.durationColor;
		}
	}

	/**
	 * An effect's level after its name: none at level I, the language's numeral where it has one (vanilla's go to X),
	 * the number past that. Vanilla's inventory stops at IV, and showed nothing above it (RLCraft's RLMixins patched
	 * that in for the HUD's class of before 4.0.0). The client has the amplifier as the server sent it, a byte read
	 * signed (SPacketEntityEffect): 128 to 255 arrive as -128 to -1, levels 129 to 256 that showed none.
	 */
	@Nullable
	static String levelText(final int amplifier, @Nonnull final Predicate<String> hasKey,
			@Nonnull final Function<String, String> format) {
		final int level = (amplifier & 0xFF) + 1;
		if (level < 2)
			return null;
		final String key = "enchantment.level." + level;
		return hasKey.test(key) ? format.apply(key) : Integer.toString(level);
	}

	protected final ObjectArray<PotionInfo> potions = new ObjectArray<>();

	// An effect whose mod draws its own text (shouldRenderInvText false, its renderInventoryEffect drawing it) is
	// listed, as the inventory lists it: left out, it showed nowhere, vanilla's icons being hidden
	private boolean skipDisplay(@Nonnull final PotionEffect effect) {
		final Potion potion = effect.getPotion();
		return potion == null || !potion.shouldRenderHUD(effect);
	}

	private boolean f3Active() {
		return Minecraft.getMinecraft().gameSettings.showDebugInfo;
	}
	
	void tick(final Minecraft client) {
		this.potions.clear();
		if (!ModOptions.potionHud.enabled || ModOptions.potionHud.none)
			return;

		final EntityPlayer player = client.player;
		if (player == null)
			return;

		final Collection<PotionEffect> collection = player.getActivePotionEffects();
		if (collection == null || collection.isEmpty())
			return;

		for (final PotionEffect effect : Ordering.natural().reverse().sortedCopy(collection)) {
			if (!skipDisplay(effect))
				this.potions.add(new PotionInfo(effect));
		}
	}

	// InventoryEffectRenderer.hasActivePotionEffects: whether the inventory draws its potion list; null if not found
	private static final Field INVENTORY_LIST = findInventoryListField();
	private static boolean inventoryListFailed;

	private static Field findInventoryListField() {
		try {
			return ObfuscationReflectionHelper.findField(InventoryEffectRenderer.class, "field_147045_u");
		} catch (final Exception ex) {
			ModBase.log().warn("Can't find the inventory's potion list flag; Hide Inventory Potion List won't work");
			return null;
		}
	}

	/**
	 * Keeps the inventory where it is when there are potion effects (vanilla moves the creative inventory right to make
	 * room for its list), with the list hidden (#2)
	 */
	@SubscribeEvent
	public void potionShift(final GuiScreenEvent.PotionShiftEvent event) {
		if (ModOptions.potionHud.hideInventoryList)
			event.setCanceled(true);
	}

	/**
	 * Hides the inventory's potion list (#2). The flag is cleared here, inside GuiContainer.drawScreen: after
	 * GuiInventory.drawScreen sets it each frame, before InventoryEffectRenderer.drawScreen reads it to draw the list.
	 */
	@SubscribeEvent
	public void hideInventoryList(final GuiContainerEvent.DrawForeground event) {
		if (!ModOptions.potionHud.hideInventoryList || INVENTORY_LIST == null || inventoryListFailed
				|| !(event.getGuiContainer() instanceof InventoryEffectRenderer))
			return;
		try {
			INVENTORY_LIST.setBoolean(event.getGuiContainer(), false);
		} catch (final Exception ex) {
			inventoryListFailed = true;
			ModBase.log().error("Can't hide the inventory's potion list", ex);
		}
	}

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void render(final RenderGameOverlayEvent.Pre event) {

		if (ModOptions.potionHud.none && event.getType() == ElementType.POTION_ICONS) {
			event.setCanceled(true);
			return;
		}

		if (event.getType() != ElementType.POTION_ICONS || this.potions.size() == 0) {
			return;
		}

		event.setCanceled(true);
		
		if (f3Active()) {
			return;
		}

		final ScaledResolution resolution = event.getResolution();
		// The panel is drawn 2 in and 140 wide: placed by 120, the top right anchor's ran off the right edge
		final float SCALE = ModOptions.potionHud.scale;
		final float GUILEFT = ModOptions.potionHud.anchor == PotionHudAnchor.TOP_LEFT
				? ModOptions.potionHud.leftOffset
				: resolution.getScaledWidth() - ModOptions.potionHud.leftOffset - PANEL_RIGHT * SCALE;
		// Below the compass and watch where they are shown along the top over the panel's span: it drew over them
		final float GUITOP = Math.max(ModOptions.potionHud.topOffset,
				OverlayManager.instance().margin().topReachOver(ModOptions.compassAndClock.marginPosition,
						resolution.getScaledWidth(), GUILEFT, GUILEFT + PANEL_RIGHT * SCALE));
		final float alpha = ModOptions.potionHud.transparency;
		// The font draws a color whose alpha is under 4 of 255 fully opaque: below that, no text, as the panel shows
		// next to nothing
		final boolean drawText = alpha * 255F >= 4F;

		final Minecraft mc = Minecraft.getMinecraft();
		final FontRenderer font = mc.fontRenderer;

		final int guiLeft = 2;
		int guiTop = 2;

		GlStateManager.pushMatrix();
		try {
			GlStateManager.translate(GUILEFT, GUITOP, 0.0F);
			GlStateManager.scale(SCALE, SCALE, SCALE);
			GlStateManager.enableAlpha();
			GlStateManager.enableBlend();

			int k = 33;

			if (this.potions.size() > 7) {
				k = 198 / (this.potions.size() - 1);
			}

			for (final PotionInfo potion : this.potions) {

				mc.getTextureManager().bindTexture(GuiContainer.INVENTORY_BACKGROUND);

				GlStateManager.color(1.0F, 1.0F, 1.0F, alpha);
				this.drawTexturedModalRect(guiLeft, guiTop, 0, 166, 140, 32);

				// As vanilla's inventory draws an effect (InventoryEffectRenderer), which this looks like: the icon,
				// then the potion's own drawing. Through Forge's newer renderInventoryEffect, which calls the deprecated
				// one: a mod overriding only the newer one (Scaling Feast) had no icon when the deprecated ones were
				// called (#13). A mod that draws its icon only in renderHUDEffect gets that, as before 4.0.0
				if (potion.hasStatusIcon()) {
					final int l = potion.getStatusIconIndex();
					this.drawTexturedModalRect(guiLeft + 6, guiTop + 7, 0 + l % 8 * 18, 198 + l / 8 * 18, 18, 18);
				}
				this.drawModded(potion, guiLeft, guiTop, alpha);

				final String potionText = potion.getEffectText();
				final String durationText = potion.getDurationText();
				if (drawText && potionText != null) {
					font.drawStringWithShadow(potionText, guiLeft + 10 + 18, guiTop + 6, potion.getEffectColor());
					font.drawStringWithShadow(durationText, guiLeft + 10 + 18, guiTop + 6 + 10,
							potion.getDurationColor());
				}

				guiTop += k;
			}
		} finally {
			// Left as vanilla's potion icons leave it: blended, untinted (alpha test and blend were turned off, which
			// the HUD's later parts and other mods' drawing didn't expect)
			GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
			GlStateManager.popMatrix();
		}
	}

	private static final int PANEL_RIGHT = 142;

	// Potions whose mod's drawing failed, logged once each; the rest of the HUD draws on
	private final Set<Potion> failed = new HashSet<>();
	// Whether a potion's class draws its icon only through renderHUDEffect (not renderInventoryEffect)
	private final Map<Class<?>, Boolean> hudOnly = new HashMap<>();

	/**
	 * A mod's own drawing for its effect, guarded: one that throws (a mod built against another Forge or API) costs
	 * its icon, logged once, not the game each frame. The Tessellator is finished if it was left building, so the
	 * next panel draws.
	 */
	private void drawModded(@Nonnull final PotionInfo info, final int x, final int y, final float alpha) {
		final Potion potion = info.getPotion();
		if (this.failed.contains(potion))
			return;
		try {
			if (!info.hasStatusIcon() && this.hudOnly.computeIfAbsent(potion.getClass(), PotionHud::drawsOnlyInHud))
				potion.renderHUDEffect(info.getPotionEffect(), this, x + 3, y + 4, this.zLevel, alpha);
			else
				potion.renderInventoryEffect(info.getPotionEffect(), this, x, y, this.zLevel);
		} catch (final VirtualMachineError fatal) {
			throw fatal;
		} catch (final Throwable t) {
			this.failed.add(potion);
			ModBase.log().error(String.format("Potion HUD: drawing %s's icon failed; it is left out (logged once)",
					potion.getRegistryName()), t);
			try {
				// Throws if it isn't building, which is how 1.12.2 tells
				Tessellator.getInstance().getBuffer().finishDrawing();
			} catch (final IllegalStateException notBuilding) {
				// Nothing to finish
			}
		}
	}

	// A potion class that overrides renderHUDEffect but neither renderInventoryEffect: its icon is drawn there
	private static boolean drawsOnlyInHud(@Nonnull final Class<?> type) {
		final boolean hud = overrides(type, "renderHUDEffect", PotionEffect.class, Gui.class, int.class, int.class,
				float.class, float.class)
				|| overrides(type, "renderHUDEffect", int.class, int.class, PotionEffect.class, Minecraft.class,
						float.class);
		final boolean inventory = overrides(type, "renderInventoryEffect", PotionEffect.class, Gui.class, int.class,
				int.class, float.class)
				|| overrides(type, "renderInventoryEffect", int.class, int.class, PotionEffect.class, Minecraft.class);
		return hud && !inventory;
	}

	private static boolean overrides(@Nonnull final Class<?> type, @Nonnull final String name,
			@Nonnull final Class<?>... parameters) {
		try {
			return type.getMethod(name, parameters).getDeclaringClass() != Potion.class;
		} catch (final NoSuchMethodException ex) {
			return false;
		}
	}
}
