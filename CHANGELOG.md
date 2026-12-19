### DynamicSurroundingsHuds-1.12.2-4.0.0 (not released yet)
**Requirements**
* Forge 2847+, OreLib-1.12.2-3.7.0+
* Dynamic Surroundings is no longer needed; it works beside it as before

**New from the 26.x line of Dynamic Surroundings**
* Compass: new band and rose textures; the roses lie flat in front of you and turn with your heading
* Clock: a pocket watch (classic or square) with ticking hands, a day and night window, and a window showing the season (with Serene Seasons, or Dynamic Surroundings 4.1.0's simulated seasons) or the moon's phase; or the time and season as text above the hot bar, or both
* Compass and watch can be shown in a side or corner of the screen while they are in the hot bar, and scaled
* Light level overlay: numbers lie flat on the blocks and turn to read upright, a legend says what the colors mean, a new sky light mode, and it costs far less (it looks again only where something changed)
* A compass or clock in a dimension where it can't work spins

**Changes**
* Config: one folding list with sliders, as Dynamic Surroundings 4.1.0's; settings from 3.6 are carried over
* The compass and clock no longer show coordinates, biome, time of day or session time, as in the 26.x line
* Serene Seasons' season clock now shows the watch and the time as well as the season
* An overlay that fails is logged and the others carry on, rather than ending the game
* Hide Inventory Potion List: an option to hide the potion effects listed beside the inventory, which then stays centered (#2)

**Fixes**
* Potion icons that other mods draw themselves (Scaling Feast's) were invisible in the potion HUD (#13)
* Light levels missing around Malisis Doors' Hi-tech doors, depending on where you looked (#4)

### DynamicSurroundingsHuds-1.12.2-3.6.0.0
**Requirements**
* Forge 2779+
* OreLib-1.12.2-3.6.0.0+

**What's New**
* Don't display potion icons when F3 debug is active

**Changes**
* Update to support Serene Seasons 1.12.2-1.2.18.  If you use Serene Seasons you must update otherwise Huds will not start!
* If you use Dynamic Surroundings you will need to update to 1.12.2-3.6.0.0+ otherwise Huds will not start!
* Lowered event handling priority for PotionHUD renderer

### DynamicSurroundingsHuds-1.12.2-3.5.4.0
**Requires OreLib-1.12.2-3.5.2.1!**

**What's New**
The HUD features for Dynamic Surroundings have been moved into a separate mod.  If you are going to use this
HUD mod make sure you are using Dynamic Surroundings v3.5.4.0 otherwise it will not load due to a dependency
conflict.