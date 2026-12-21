# Dynamic Surroundings: HUDs 1.12.2 — working notes

The HUDs split out of Dynamic Surroundings 1.12.2 (MIT, `LICENSE.md`; textures credited in `CREDITS.md`, which goes
in the jar, and as `assets/dshuds/credits.md` for Dynamic Surroundings' Attributions screen; `CreditsTests` checks
every texture is named in it and that it has no HTML or code marks its Markdown parser can't show): a compass, a clock and pocket watch, the light level overlay, a potion HUD, and keys for the selection
box and chunk borders. Mod id `dshuds`. Branch `OreCruncher/1.12.2-4.0.0` is 4.0.0: the build moved to Dynamic
Surroundings 1.12.2's, the compass, clock and light levels are the 26.x line's, the config is OreLib's. It needs no
Dynamic Surroundings (3.6 only named it for load order); it works beside it.

## Build
- Dynamic Surroundings 1.12.2's build, trimmed (no Mixin, bench or optional mods but Serene Seasons): RetroFuturaGradle
  2.0.3 on Gradle 9.7, run on JDK 25; the mod compiles with JDK 17 at `--release 8` with Jabel (`var`, switch
  expressions; no records) and runs and tests on Java 8. Git Bash:
  `JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-25.0.4.101-hotspot" ./gradlew build`
- Jar: `build/libs/dynamicsurroundingshuds-forge-1.12.2-<version>.jar`. `runClient` is the dev client (`run/`),
  `runObfClient` the release jar from `run/obfuscated/mods`, with `-PobfMods=<folder>` adding that folder's jars.
- MCP `snapshot` `20171003`, as Dynamic Surroundings. `ModInfo.VERSION` and the rest come from `Tags`
  (`injectTags`, from `gradle.properties`); `ModInfo.DEPENDENCIES` takes the OreLib version from `orelib_version`.
- OreLib 3.7.0 is required (its `ConfigProcessor` enums and sliders, and the fold-out config screen,
  `lib/gui/config`). Not released yet: `orelib_file` is empty, so the build uses the jar built in the checkout beside
  this one (`../OreLib/build/libs`; build it there first), `-Porelib_jar=<jar>` picks another, and CI builds
  `ORELIB_REF`'s branch. Set `orelib_file` once it is on CurseForge.
- Serene Seasons is `compileOnly` (`sereneseasons_file`), named only in `compat/Seasons`' nested class once it is
  loaded.
- `version.json` is Forge's update file (`update_url`: `master`'s copy); `VersionJsonTests` fails a build whose
  version isn't listed or that Forge's Gson can't read.
- Test packs: `python scripts/test-pack.py <pack> [--list]` (Dynamic Surroundings' script, without the Mixin
  provider) fetches a `scripts/test-packs/<pack>.json` list of Modrinth and CurseForge slugs into
  `build/test-packs/<pack>`, and prints the run: `./gradlew runObfClient -PobfMods=build/test-packs/<pack>`.
  CurseForge files from before loaders were tagged (Malisis', 2018) are taken too. `issues` holds the mods of open
  issues (Scaling Feast, Malisis Doors); two of them bundle an old Mixin that fails alone, so it brings MixinBooter,
  whose jar sorts first.
- Tests: `./gradlew test` (JUnit 5), no game running. `ModOptionsMigrationTests` reads a 3.6 config file through
  Forge's `Configuration`, whose file constructor asks FML for the game folder: the test sets
  `FMLInjectionData.minecraftHome` by reflection.

## Options (ModOptions)
- OreLib's `ConfigProcessor`, as Dynamic Surroundings': categories `compassandclock`, `lightlevel`, `potionhud`,
  `general`, shown in that order by `gui/HudsConfigGui` (a `GuiTreeConfig`; the screen itself is OreLib's, changed
  there). Enum options are saved by name in lower case; ranged numbers marked `@Slider` are sliders
  (`ModOptionsTests` checks each option and category has its name and tooltip in `en_us`, and each slider a range).
- 3.6's Forge `@Config` file is read through: every option kept its language key, and moved ones have `@MovedFrom`
  (old name, old category). The enums take an old int as its ordinal, so their constants stay in the old order:
  `CompassStyle`'s `NONE` is last, `LightLevelMode`'s `BLOCK_SKY` before `SKY`. `ModOptions.migrate` handles what
  `@MovedFrom` can't: a compass or clock switched off becomes the style `none`; the dropped options (compass
  transparency and coordinate format, caution indicator, the clock category) are removed.
  `ModOptionsMigrationTests` holds this.
- New text goes in `en_us` only; `ru_ru` keeps the lines for options that still exist.

## Following the 26.x line
- The compass, clock, margin layout, overlay manager, light level overlay, `SectionWindow`, `ColorGradient`, the
  config enums and the two test classes follow the 26.x line's (https://github.com/OreCruncher/DynamicSurroundingsFabric,
  checkout `../DynamicSurroundingsFabric`), each with a marker above `package`:
  `// 26.x source: common/src/main/java/org/orecruncher/dsurround/gui/overlay/ClockOverlay.java @ 9c13f29c0b`
  (26.3 5.4.0's branch). The commit is the version ours matches. This repository has no `port-status.py`: to see
  what changed there since, `git log 9c13f29c0b..<branch> -- <path>` in the 26.x checkout (Dynamic Surroundings'
  `scripts/port-status.py --repo` can also be pointed at it).
- Ported files keep 26.x's form (SPDX header naming this repository, four spaces); the rest keep the repository's
  (tabs, long MIT header). Where ours departs from 26.x it says why in a comment there.
- Left out of 26.x's overlays: the target portrait, the diagnostics overlay, item tags for compasses and clocks
  (vanilla's compass; vanilla's clock and Serene Seasons' season clock).

## Overlays
- `gui/overlay/OverlayManager` ticks each overlay at the client tick's end and draws it after the whole HUD
  (`RenderGameOverlayEvent.Post`, `ALL`), each guarded: one that throws is logged once ("failed ticking/drawing") and
  the rest carry on. The potion HUD draws in vanilla's potion icons' place (`Pre`, `POTION_ICONS`), as before.
- The potion HUD draws each effect as vanilla's inventory does: the status icon if the potion has one, then Forge's
  newer `renderInventoryEffect(effect, gui, x, y, z)`. Forge's newer hooks call the deprecated ones, not the other
  way round: calling the deprecated `renderHUDEffect`/`renderInventoryEffect` missed mods overriding only the newer
  ones (Scaling Feast's icons were invisible, #13). A potion with no status icon whose class overrides only
  `renderHUDEffect` is drawn through that (what 3.6 called for icon-less potions; found by reflection, kept per
  class). The mod's drawing is guarded: a throw (an `Error` from a mod built against another API included) leaves
  that potion's drawing out, logged once, and finishes the Tessellator if it was left building; the panel's matrix
  is popped whatever happens.
- Effects whose mod draws its own text (`shouldRenderInvText` false) are listed, their text left to the mod, as the
  inventory does: left out, they showed nowhere. The top right anchor places the panel by its 142 wide (it used 120
  and ran off the edge). Under 4/255 transparency no text is drawn (the font draws such an alpha opaque). It ends
  blended and untinted, as vanilla's icons leave it; `GuiDraw.end()` leaves blend on too, as Forge does after the HUD.
- Where the compass and watch are in the margin along the top (`TOP_LEFT`, `TOP`, `TOP_RIGHT`) and cross the
  panel's span, the potion HUD starts below them (`MarginLayout.topReachOver`, this line's own; `MarginTopReachTests`):
  it drew over them. The sizes are the ones the compass and watch noted on their last tick.
- Each effect's level follows its name at every level (`PotionHud.levelText`: the language's `enchantment.level.N`,
  vanilla's to X, then the number); vanilla's inventory stops at IV. RLCraft's RLMixins patched that into the HUD's
  class before 4.0.0 (`dshuds.hud.PotionHUD$PotionInfo`); since the class moved its mixin finds nothing, a warning only.
  The amplifier reaches the client as a signed byte, so it is read `& 0xFF`: levels 129 to 256 showed none.
- Hide Inventory Potion List (`potionHud.hideInventoryList`, #2): `PotionHud` clears `InventoryEffectRenderer`'s
  `hasActivePotionEffects` (`field_147045_u`, by reflection) in `GuiContainerEvent.DrawForeground`, the one point
  inside `drawScreen` after `GuiInventory` sets it each frame and before the list is drawn; and cancels
  `PotionShiftEvent`, so the creative inventory isn't moved right for a list it no longer shows.
- `GuiDraw` is what 26.x's drawing context gives: a blit at fractional positions from part of a texture, blended,
  and vanilla's tooltip box at the GUI's depth.
- Compass: shown while held (or, in the margin, while in the hot bar); it spins outside a surface world, as vanilla's
  does. Roses are squashed by `cos(65°)` rather than tilted (the GUI's projection is orthographic).
- Clock: the text above the hot bar (the time and Serene Seasons' season; the old coordinates, biome and session time
  are gone, as on 26.x), and the pocket watch above the crosshair or in the margin. Its lower disc shows the season,
  else the moon's phase.
- Seasons (`compat/Seasons`): with Dynamic Surroundings 4.1.0+ installed, its `api/ClientSeasons.subSeason(World)`
  (0 early spring to 11 late winter, -1 none), found by reflection (a `MethodHandle`, once), so HUDs doesn't need it:
  that is Serene Seasons where it gives the dimension seasons and Dynamic Surroundings' simulated seasons where they
  are on. Without it, or with an older Dynamic Surroundings (logged once), Serene Seasons' own where
  `SeasonsConfig.isDimensionWhitelisted`. A throw from Dynamic Surroundings is logged once and Serene's used from
  then on. Keep the names: Dynamic Surroundings' `ClientSeasonsTests` holds its side to them.
- Sky (`compat/Sky`): a dimension whose sun never moves can have one held by Dynamic Surroundings (its dimension
  configs' `sunAngle`; the Twilight Forest at midnight), which its effects follow. With 4.1.0+ the clock's time,
  hands, day disc and text color follow it too: its `api/ClientSky.heldSunAngle(World)` (degrees, NaN for the game's
  sun), found as the seasons are, but on first use; the day count stays the game's. Without it, the game's sun and
  time. `ClientSkyTests` holds Dynamic Surroundings' side to the names.
- `MarginLayout` places the compass and watch in a side or corner, and tells the light level legend how far up they
  reach in the bottom right.

## Light level overlay
- F7 turns it on, Ctrl+F7 cycles the mode, Shift+F7 hides the safe blocks (the last two until a restart or the config
  screen's Done). Off when the player leaves the world.
- `LightLevelField` keeps what it found a section at a time (`lib/scanner/SectionWindow`): looked at again only where
  a block, its light or its chunk changed, the nearest first, 12 a tick; light changes only re-read the light. It
  hears of changes through an `IWorldEventListener` on each client world: block updates, `notifyLightSet` (each
  block, marking its section) and `markBlockRangeForRenderUpdate` (how 1.12.2 says a chunk arrived). Only the
  player's world, on the game's thread: Futurepack sets blocks in a client world of its own from its own thread.
- Spawning: where vanilla's `ON_GROUND` placement allows (`WorldEntitySpawner.canCreatureTypeSpawnAtLocation`) and
  the brighter of block light and the sky's is at most the Mob Spawn Light Threshold (7, `EntityMob`'s); caution
  where only the sky keeps it above that. A thunderstorm darkens the sky by 10, night by up to 11. 1.12.2 has no
  block light limit per dimension (26.x's `blockLimit`, passed as 15).
- A spot holding a block with a collision box of any height (a slab, farmland, a path, a carpet, snow past one layer)
  is never a spawn spot: vanilla's placement check passes it, but the mob collides there (`isNotColliding`). Such a
  spot is labeled only where the spot above isn't: its top is that spot's floor, and both were labeled there, one
  over the other (the upper one stays, with the space's own light). On snow, labels sit on its top as drawn (the
  collision is a layer lower); one layer of snow is nothing to stand on for the spot above. Where the occupied spot
  is labeled, a slab, stairs, farmland or a path (opaque in 1.12.2, storing 0) reads the brightest neighbor above or
  beside, as `World.getLight(pos, true)` does; not the other blocks the game reads so (plants, torches: every block
  with no opacity), which store their own (a torch's spot read 13). 26.x reads its light engine. A red 0 showed on
  every slab floor and farm. A light change marks the sections below and beside where it is at their edge.
- Drawing (`LightLevelRenderer`, at `RenderWorldLastEvent`): one batch of quads from `LightLevelAtlas`, the numbers
  0 to 15 drawn once into a texture through OreLib's `GeneratedTexture` (a framebuffer read back, so stored bottom
  row first: `sampledV`), before the frame (`RenderTickEvent` start). Redrawn after a resource reload or a change to
  the Unicode font. Where framebuffers aren't safe (OptiFine, or switched off: `OpenGlUtil.areFrameBuffersSafe`)
  each number is drawn with the font instead, as 3.6 did; that path hasn't been tried in game yet. A throw while
  drawing turns the overlay off and is logged. A failed atlas draw (OreLib 3.7.0's `tryUpdateTexture` says so; it
  used to print the error and leave a blank texture taken as drawn) falls back to the font. The lightmap is left
  off after drawing, as vanilla had it: turned back on, the HUD drew darker at night in third person and with F1.
- Its sections are culled by a `Frustum` worked out each frame as drawing starts (`ClippingHelperImpl.getInstance()`
  reads the GL matrices then): that helper is one shared instance, worked out again by whoever asks, and one kept
  from earlier held whatever a mod last set (Malisis Doors' Hi-tech door, drawn with its own matrices: whole sections
  went missing while it was in view, #4).
- The legend (bottom right, off with F3) is translated: `dshuds.text.lightLevel.legend.*` (a test checks).

## Keys
- B toggles the selection box (OreLib's `EntityRendererUtil`), F9 the chunk borders, F7 the light levels; each
  says so in chat unless Hide Chat Notices is on.
