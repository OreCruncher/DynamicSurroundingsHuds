// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

package org.orecruncher.dshuds;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.orecruncher.lib.ConfigProcessor.Category;
import org.orecruncher.lib.ConfigProcessor.LangKey;
import org.orecruncher.lib.ConfigProcessor.Option;
import org.orecruncher.lib.ConfigProcessor.RangeFloat;
import org.orecruncher.lib.ConfigProcessor.RangeInt;
import org.orecruncher.lib.ConfigProcessor.Slider;

/**
 * The options as the config screen shows them: each with a name and description in en_us (the screen's label and
 * tooltip), and each slider over a range narrow enough to drag to a value, found by a language key of its own.
 */
public class ModOptionsTests {

    // The most values a slider covers: one a pixel or two of a config screen's control
    private static final double MOST_STEPS = 500;

    private static List<Field> options() {
        List<Field> found = new ArrayList<>();
        for (Class<?> category : ModOptions.class.getDeclaredClasses())
            if (category.isAnnotationPresent(Category.class))
                for (Field field : category.getDeclaredFields())
                    if (field.isAnnotationPresent(Option.class))
                        found.add(field);
        return found;
    }

    private static Properties english() throws IOException {
        Properties lang = new Properties();
        try (InputStream in = ModOptionsTests.class.getResourceAsStream("/assets/dshuds/lang/en_us.lang")) {
            lang.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return lang;
    }

    @Test
    void eachOptionAndCategoryIsNamedAndDescribed() throws IOException {
        Properties lang = english();
        List<String> keys = new ArrayList<>();
        for (Field field : options()) {
            LangKey key = field.getAnnotation(LangKey.class);
            assertTrue(key != null, field.getName() + " has no language key");
            keys.add(key.value());
        }
        for (Class<?> category : ModOptions.class.getDeclaredClasses())
            if (category.isAnnotationPresent(Category.class))
                keys.add(category.getAnnotation(LangKey.class).value());
        for (String key : keys) {
            assertTrue(lang.containsKey(key), key + " isn't in en_us");
            assertTrue(lang.containsKey(key + ".tooltip"), key + ".tooltip isn't in en_us");
        }
    }

    @Test
    void eachSliderHasANarrowRangeAndAKeyOfItsOwn() {
        Set<String> keys = new HashSet<>();
        int sliders = 0;
        for (Field field : options()) {
            Slider slider = field.getAnnotation(Slider.class);
            if (slider == null)
                continue;
            sliders++;
            String name = field.getDeclaringClass().getSimpleName() + "." + field.getName();
            assertTrue(keys.add(field.getAnnotation(LangKey.class).value()), name + " shares its language key");
            if (field.getType() == int.class) {
                RangeInt range = field.getAnnotation(RangeInt.class);
                assertTrue(range != null && range.min() != Integer.MIN_VALUE && range.max() != Integer.MAX_VALUE,
                        name + " needs both ends of its range");
                assertTrue(range.max() - range.min() <= MOST_STEPS, name + " has too wide a range for a slider");
                assertEquals(0, slider.decimals(), name + " is a whole number");
            } else {
                assertEquals(float.class, field.getType(), name + " is an int or a float");
                RangeFloat range = field.getAnnotation(RangeFloat.class);
                assertTrue(range != null && range.min() != -Float.MAX_VALUE && range.max() != Float.MAX_VALUE,
                        name + " needs both ends of its range");
                assertTrue((range.max() - range.min()) * Math.pow(10, slider.decimals()) <= MOST_STEPS,
                        name + " has too wide a range for its decimals");
            }
        }
        assertTrue(sliders >= 5, "sliders: " + sliders);
    }
}
