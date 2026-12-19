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

package org.orecruncher.dshuds;

import java.util.Locale;

import javax.annotation.Nonnull;

import org.orecruncher.dshuds.config.ClockStyle;
import org.orecruncher.dshuds.config.CompassStyle;
import org.orecruncher.dshuds.config.LightLevelColors;
import org.orecruncher.dshuds.config.LightLevelMode;
import org.orecruncher.dshuds.config.MarginPosition;
import org.orecruncher.dshuds.config.PocketWatchStyle;
import org.orecruncher.dshuds.config.PotionHudAnchor;
import org.orecruncher.lib.ConfigProcessor;
import org.orecruncher.lib.ConfigProcessor.Category;
import org.orecruncher.lib.ConfigProcessor.Comment;
import org.orecruncher.lib.ConfigProcessor.DefaultValue;
import org.orecruncher.lib.ConfigProcessor.LangKey;
import org.orecruncher.lib.ConfigProcessor.MovedFrom;
import org.orecruncher.lib.ConfigProcessor.Option;
import org.orecruncher.lib.ConfigProcessor.RangeFloat;
import org.orecruncher.lib.ConfigProcessor.RangeInt;
import org.orecruncher.lib.ConfigProcessor.Slider;

import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

/**
 * The mod's options, read from and written to config/dshuds.cfg by OreLib's ConfigProcessor: a category class each
 * group, laid out as Dynamic Surroundings' 26.x line's Configuration has the HUD options (its compassAndClockOptions
 * and lightLevelOptions), with this line's potion HUD beside them. Options from the Forge @Config layout before 4.0.0
 * are moved ({@link MovedFrom}, and {@link #migrate} for what that can't say), so a config written then keeps its
 * values.
 */
public final class ModOptions {

	public static final String CATEGORY_GENERAL = "general";
	public static final String CATEGORY_COMPASS_AND_CLOCK = "compassandclock";
	public static final String CATEGORY_LIGHT_LEVEL = "lightlevel";
	public static final String CATEGORY_POTION_HUD = "potionhud";

	private static final String PREFIX = "config." + ModInfo.MOD_ID;

	// The categories of the Forge @Config layout before 4.0.0 (Forge wrote them in lower case)
	static final String OLD_LOGGING = "logging";
	static final String OLD_COMPASS = "compasshud";
	static final String OLD_CLOCK = "clockhud";
	static final String OLD_LIGHT_LEVEL = "lightlevelhud";

	private ModOptions() {
	}

	@Category(CATEGORY_GENERAL)
	@LangKey(PREFIX + ".general")
	@Comment("General options for the mod")
	public static class general {

		@Option("Enable Debug Logging")
		@DefaultValue("false")
		@LangKey(PREFIX + ".logging.enableLogging")
		@Comment("Enables/disables debug logging of the mod")
		@MovedFrom(value = "enableLogging", category = OLD_LOGGING)
		public static boolean enableLogging = false;

		@Option("Enable Online Version Check")
		@DefaultValue("true")
		@LangKey(PREFIX + ".logging.enableVersionCheck")
		@Comment("Enables/disables display of version check information")
		@MovedFrom(value = "enableVersionCheck", category = OLD_LOGGING)
		public static boolean enableVersionCheck = true;

		@Option("Hide Chat Notices")
		@DefaultValue("false")
		@LangKey(PREFIX + ".logging.chatnotices")
		@Comment("Hides the chat messages saying a HUD's key turned it on or off")
		@MovedFrom(value = "hideChatNotices", category = OLD_LOGGING)
		public static boolean hideChatNotices = false;
	}

	@Category(CATEGORY_COMPASS_AND_CLOCK)
	@LangKey(PREFIX + ".compassandclock")
	@Comment("Options for the compass and clock")
	public static class compassAndClock {

		@Option("Compass Style")
		@DefaultValue("transparent_with_indicator")
		@LangKey(PREFIX + ".compassandclock.compassStyle")
		@Comment("Style of compass rendering, or NONE for no compass display")
		@MovedFrom(value = "style", category = OLD_COMPASS)
		public static CompassStyle compassStyle = CompassStyle.TRANSPARENT_WITH_INDICATOR;

		@Option("Clock Style")
		@DefaultValue("pocket_watch")
		@LangKey(PREFIX + ".compassandclock.clockStyle")
		@Comment("Style of clock rendering, or NONE for no clock display")
		public static ClockStyle clockStyle = ClockStyle.POCKET_WATCH;

		@Option("Pocket Watch Style")
		@DefaultValue("classic")
		@LangKey(PREFIX + ".compassandclock.watchStyle")
		@Comment("Look of the pocket watch: CLASSIC (a worn round watch) or SQUARE (a pixel art square watch)")
		public static PocketWatchStyle watchStyle = PocketWatchStyle.CLASSIC;

		@Option("Show In Margin")
		@DefaultValue("false")
		@LangKey(PREFIX + ".compassandclock.showInMargin")
		@Comment("Shows the compass and pocket watch in a side or corner of the screen while one is in the hot bar or off hand, rather than above the crosshair while held")
		public static boolean showInMargin = false;

		@Option("Margin Position")
		@DefaultValue("left")
		@LangKey(PREFIX + ".compassandclock.marginPosition")
		@Comment("The side or corner of the screen for the compass and pocket watch when shown there")
		public static MarginPosition marginPosition = MarginPosition.LEFT;

		@Option("Scale")
		@DefaultValue("1.0")
		@LangKey(PREFIX + ".compassandclock.scale")
		@RangeFloat(min = 0.5F, max = 4F)
		@Slider(decimals = 1)
		@Comment("Scales the display by the specified amount")
		public static float scale = 1F;
	}

	@Category(CATEGORY_LIGHT_LEVEL)
	@LangKey(PREFIX + ".lightlevelhud")
	@Comment("Options for the light level overlay")
	public static class lightLevel {

		@Option("Display Mode")
		@DefaultValue("block")
		@LangKey(PREFIX + ".lightlevelhud.displaymode")
		@Comment("The light shown on each block: BLOCK (torches and other lights), BLOCK_SKY (the brighter of the two), or SKY (as it is now)")
		@MovedFrom(value = "displayMode", category = OLD_LIGHT_LEVEL)
		public static LightLevelMode mode = LightLevelMode.BLOCK;

		@Option("Color Set")
		@DefaultValue("bright")
		@LangKey(PREFIX + ".lightlevelhud.colors")
		@Comment("The colors for the numbers: BRIGHT or DARK")
		@MovedFrom(value = "colors", category = OLD_LIGHT_LEVEL)
		public static LightLevelColors colors = LightLevelColors.BRIGHT;

		@Option("Block Range")
		@DefaultValue("16")
		@LangKey(PREFIX + ".lightlevelhud.range")
		@RangeInt(min = 8, max = 32)
		@Slider
		@Comment("How many blocks out from the player light levels are shown")
		@MovedFrom(value = "range", category = OLD_LIGHT_LEVEL)
		public static int range = 16;

		@Option("Mob Spawn Light Threshold")
		@DefaultValue("7")
		@LangKey(PREFIX + ".lightlevelhud.mobspawnthreshold")
		@RangeInt(min = 0, max = 15)
		@Slider
		@Comment("The highest light monsters can spawn in: 7 in vanilla Minecraft; change it only for a mod that changes that")
		@MovedFrom(value = "spawnThreshold", category = OLD_LIGHT_LEVEL)
		public static int spawnThreshold = 7;

		@Option("Hide Safe Blocks")
		@DefaultValue("false")
		@LangKey(PREFIX + ".lightlevelhud.hidesafe")
		@Comment("Shows numbers only where monsters can spawn")
		@MovedFrom(value = "hideSafe", category = OLD_LIGHT_LEVEL)
		public static boolean hideSafe = false;

		@Option("Show Legend")
		@DefaultValue("true")
		@LangKey(PREFIX + ".lightlevelhud.showLegend")
		@Comment("Shows what the colors mean in the bottom right corner of the screen while light levels are shown")
		public static boolean showLegend = true;
	}

	@Category(CATEGORY_POTION_HUD)
	@LangKey(PREFIX + ".potionhud")
	@Comment("Options for the potion HUD overlay")
	public static class potionHud {

		@Option("No Potion HUD")
		@DefaultValue("false")
		@LangKey(PREFIX + ".potionhud.nohud")
		@Comment("Hides the vanilla potion HUD, and this one")
		@MovedFrom("none")
		public static boolean none = false;

		@Option("Potion HUD")
		@DefaultValue("true")
		@LangKey(PREFIX + ".potionhud.enable")
		@Comment("Shows the potion effects as icons in a corner of the screen, in place of the vanilla potion HUD")
		@MovedFrom("enabled")
		public static boolean enabled = true;

		@Option("Transparency")
		@DefaultValue("0.75")
		@LangKey(PREFIX + ".potionhud.transparency")
		@RangeFloat(min = 0F, max = 1F)
		@Slider(decimals = 2)
		@Comment("How solid the icons are drawn (higher is more solid)")
		@MovedFrom("transparency")
		public static float transparency = 0.75F;

		@Option("Horizontal Offset")
		@DefaultValue("5")
		@LangKey(PREFIX + ".potionhud.leftoffset")
		@RangeInt(min = 0)
		@Comment("Offset from the side of the screen")
		@MovedFrom("leftOffset")
		public static int leftOffset = 5;

		@Option("Vertical Offset")
		@DefaultValue("5")
		@LangKey(PREFIX + ".potionhud.topoffset")
		@RangeInt(min = 0)
		@Comment("Offset from the top of the screen")
		@MovedFrom("topOffset")
		public static int topOffset = 5;

		@Option("Display Scale")
		@DefaultValue("0.75")
		@LangKey(PREFIX + ".potionhud.scale")
		@RangeFloat(min = 0.25F, max = 1F)
		@Slider(decimals = 2)
		@Comment("Size of the icons (lower is smaller)")
		@MovedFrom("scale")
		public static float scale = 0.75F;

		@Option("HUD Location")
		@DefaultValue("top_left")
		@LangKey(PREFIX + ".potionhud.location")
		@Comment("The corner of the screen the potion HUD is drawn in")
		@MovedFrom("anchor")
		public static PotionHudAnchor anchor = PotionHudAnchor.TOP_LEFT;

		@Option("Hide Inventory Potion List")
		@DefaultValue("false")
		@LangKey(PREFIX + ".potionhud.hideinventory")
		@Comment("Hides the list of potion effects beside the inventory (and the creative inventory), which stays centered")
		public static boolean hideInventoryList = false;
	}

	/**
	 * Reads the options from the config, after bringing a config written before 4.0.0 into the new layout
	 */
	public static void load(@Nonnull final Configuration config) {
		migrate(config);
		ConfigProcessor.process(config, ModOptions.class);
	}

	/**
	 * What {@link MovedFrom} can't say of the layout before 4.0.0: the compass and clock each had a switch, now their
	 * style's NONE (as on the 26.x line), and options that went (the compass's transparency and coordinate format, the
	 * light level's caution switch, now always on) are taken out of the file.
	 */
	static void migrate(@Nonnull final Configuration config) {
		if (config.hasCategory(OLD_COMPASS)) {
			final ConfigCategory compass = config.getCategory(OLD_COMPASS);
			// Its style moves to the new option; off, the move takes NONE instead
			if (isFalse(compass.get("enable")))
				compass.put("style", new Property("style", Integer.toString(CompassStyle.NONE.ordinal()),
						Property.Type.INTEGER));
			compass.remove("enable");
			compass.remove("transparency");
			compass.remove("coordFormat");
		}
		if (config.hasCategory(OLD_CLOCK)) {
			final ConfigCategory clock = config.getCategory(OLD_CLOCK);
			if (isFalse(clock.get("enable"))) {
				final ConfigCategory target = config.getCategory(CATEGORY_COMPASS_AND_CLOCK);
				if (!target.containsKey("Clock Style"))
					target.put("Clock Style", new Property("Clock Style",
							ClockStyle.NONE.name().toLowerCase(Locale.ENGLISH), Property.Type.STRING));
			}
			config.removeCategory(clock);
		}
		if (config.hasCategory(OLD_LIGHT_LEVEL))
			config.getCategory(OLD_LIGHT_LEVEL).remove("indicateCaution");
	}

	private static boolean isFalse(final Property property) {
		return property != null && "false".equalsIgnoreCase(property.getString().trim());
	}
}
