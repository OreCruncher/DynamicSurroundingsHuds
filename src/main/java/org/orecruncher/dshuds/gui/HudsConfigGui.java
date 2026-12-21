// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

package org.orecruncher.dshuds.gui;

import java.util.ArrayList;

import org.orecruncher.dshuds.ModBase;
import org.orecruncher.dshuds.ModInfo;
import org.orecruncher.dshuds.ModOptions;
import org.orecruncher.lib.gui.config.GuiTreeConfig;

import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * The config screen: Dynamic Surroundings' (OreLib's GuiTreeConfig), its categories folding open in place, in the
 * order of the 26.x line's screen (compass and clock, then light levels), the potion HUD and general options after
 */
@SideOnly(Side.CLIENT)
public class HudsConfigGui extends GuiTreeConfig {

	private final Configuration config = ModBase.config();

	public HudsConfigGui(final GuiScreen parentScreen) {
		super(parentScreen, new ArrayList<>(), ModInfo.MOD_ID, false, false, ModInfo.MOD_NAME);
		this.titleLine2 = this.config.getConfigFile().getAbsolutePath();
		addCategory(this.config.getCategory(ModOptions.CATEGORY_COMPASS_AND_CLOCK));
		addCategory(this.config.getCategory(ModOptions.CATEGORY_LIGHT_LEVEL));
		addCategory(this.config.getCategory(ModOptions.CATEGORY_POTION_HUD));
		addCategory(this.config.getCategory(ModOptions.CATEGORY_GENERAL));
	}

	@Override
	protected void doFixups() {
		// Written out, and the options read back, before Forge's config changed events go out
		this.config.save();
		ModOptions.load(this.config);
	}
}
