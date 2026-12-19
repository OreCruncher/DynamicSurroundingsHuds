package org.orecruncher.dshuds.gui.overlay;

import org.junit.jupiter.api.Test;

import java.util.function.Function;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * An effect's level after its name: every level shown, past IV too (vanilla's inventory stopped there).
 */
class PotionHudLevelTests {

    // Vanilla's en_us has enchantment.level.1 to 10
    private static final Predicate<String> HAS_KEY = key -> {
        final int level = Integer.parseInt(key.substring("enchantment.level.".length()));
        return level >= 1 && level <= 10;
    };
    private static final String[] NUMERALS = { "", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X" };
    private static final Function<String, String> FORMAT = key -> NUMERALS[Integer
            .parseInt(key.substring("enchantment.level.".length()))];

    @Test
    void levelOneHasNone() {
        assertNull(PotionHud.levelText(0, HAS_KEY, FORMAT));
    }

    @Test
    void levelsPastFourShow() {
        assertEquals("II", PotionHud.levelText(1, HAS_KEY, FORMAT));
        assertEquals("IV", PotionHud.levelText(3, HAS_KEY, FORMAT));
        assertEquals("V", PotionHud.levelText(4, HAS_KEY, FORMAT));
        assertEquals("X", PotionHud.levelText(9, HAS_KEY, FORMAT));
    }

    @Test
    void pastTheLanguageIsTheNumber() {
        assertEquals("11", PotionHud.levelText(10, HAS_KEY, FORMAT));
        assertEquals("256", PotionHud.levelText(255, HAS_KEY, FORMAT));
    }
}
