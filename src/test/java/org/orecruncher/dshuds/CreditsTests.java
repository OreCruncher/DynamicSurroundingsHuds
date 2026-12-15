// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

package org.orecruncher.dshuds;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * CREDITS.md credits every texture shipped, and goes in the jar where Dynamic Surroundings' Attributions screen
 * finds a mod's credits (assets/dshuds/credits.md)
 */
public class CreditsTests {

    private static String credits() throws IOException {
        return new String(Files.readAllBytes(Paths.get("CREDITS.md")), StandardCharsets.UTF_8);
    }

    @Test
    void everyTextureIsCredited() throws IOException {
        var credits = credits();
        try (Stream<Path> textures = Files.list(Paths.get("src/main/resources/assets/dshuds/textures"))) {
            textures.map(p -> p.getFileName().toString())
                    .filter(name -> name.endsWith(".png"))
                    .forEach(name -> assertTrue(credits.contains("dshuds:textures/" + name), name + " isn't in CREDITS.md"));
        }
    }

    @Test
    void theAttributionsScreenFindsThem() throws IOException {
        try (var stream = CreditsTests.class.getResourceAsStream("/assets/dshuds/credits.md")) {
            assertNotNull(stream, "processResources copies CREDITS.md to assets/dshuds/credits.md");
        }
    }

    @Test
    void noHtmlOrInlineCode() throws IOException {
        // Dynamic Surroundings' Markdown parser shows either as text
        for (var line : credits().split("\n")) {
            assertFalse(line.contains("`"), line);
            assertFalse(line.matches(".*</?[a-zA-Z]+[ >].*"), line);
            assertFalse(line.startsWith(">"), "a quote, the heading inside shown as text: " + line);
        }
    }
}
