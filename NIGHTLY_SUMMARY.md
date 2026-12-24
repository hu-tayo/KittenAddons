# KittenAddons nightly work

## Ragnarock window damage

Implemented. The window uses the existing successful-cast signal and measures nearby armor stand damage for ten seconds. A second successful cast reports the earlier result and starts a fresh window. Stands loaded at cast time are excluded. Nearby damage from party members can contribute to the total. The existing Strength announcement retains its own settings and cooldown. Window party announcements default off.

In game, enable Ragnarock and Show Rag window damage, cast Rag on a mob pack, then attack within ten seconds. Check local chat and search `logs/latest.log` for `[RagDmgDebug]`. Try a cast without hitting anything. Enable the separate party announcement to check the result in party chat and look for its `[RagDebug]` status. The build and unit tests passed before the 2.4.0 bump.

## Cat Ears

Implemented through Fabric's living-entity layer callback with cached models and a bundled texture. Me + players uses the server's listed player entries as its signal. An unlisted real player can be missed, and a listed NPC can be included. Everyone works for player models independently of their list status.

With Also humanoid mobs enabled, the layer supports vanilla humanoid models, including zombies, skeletons, wither skeletons and piglins, plus villagers and wandering traders using the villager model. It skips armor stands and nonstandard models such as creepers, spiders, endermen, iron golems and ravagers.

Open Cosmetics → Cat Ears from `/ka`. In the Hub, check yourself in F5 and in the inventory preview. Cycle Show ears on while standing near another player and a player-model NPC such as Mort in the Dungeon Hub. Wear a skull helmet, change the height offset, and turn your head while sneaking. Test the humanoid toggle next to a village or a zombie, and change the colours, scale, distance and invisible-entity setting.

The build, 58 unit tests and client game test passed. The client test checks third-person and inventory rendering, first-person hiding and the master toggle using screenshots.

## Extra modules

Planned in this order:

1. **Dungeon Drop Streaks** — Count tracked runs between detections of the selected RNG drop per profile and floor.
2. **Dungeon Floor Notes** — Show a saved personal reminder when entering a specific floor, useful for class or gear reminders.
3. **Dungeon Loadout Check** — Compare your current hotbar and worn gear with a saved reference before queuing.
4. **Dungeon Session Stats** — Compare score consistency across floors during a play session using scored runs.

The overlap check ruled out run splits, score alerts, chest profit and status overlays, and waypoint reminders. Sources include [Odin](https://modrinth.com/project/odin), [Devonian](https://github.com/Synnerz/Devonian), [Athen](https://modrinth.com/project/athen), [SkyBlockPv](https://modrinth.com/mod/skyblock-profile-viewer), and [BirdAddon](https://modrinth.com/mod/birdaddon/).

**Dungeon Drop Streaks (2.5.1).** Athen lists rare-drop alerts, and the other mods list run statistics, chest tools, profile views or M4 helpers. Their public lists did not show tracked runs between selected Catacombs drops by floor. The module uses the RNG Meter's deduplicated score and selected-drop detections, including drops found in a reward chest preview. Counts are stored by profile and floor. They start with observed runs and change when tracking a different selection.

Enable Dungeon Drop Streaks and RNG Tracker in `/ka`, then open a floor's RNG Meter with a selected reward. Finish a scored run and check local chat. Use **Show tracked streaks** to see counts after relogging or to compare normal and Master Mode floors. When the RNG tracker detects your selected drop, that floor's streak should reset. The build and unit tests passed.

**Dungeon Floor Notes (2.5.2).** Odin has position and phase waypoints, Devonian has route and lobby displays, Athen has carry and party tools, SkyBlockPv shows profiles, and BirdAddon shows M4 waypoints. Their listed features did not include a floor-specific personal reminder triggered by a dungeon entry announcement. Notes use the entry message and ignore repeats for the same floor within ten seconds. A reconnect without an entry announcement does not trigger a note.

Enable Dungeon Floor Notes in `/ka` and enter a reminder under F4 or any other floor you intend to play. Join that floor and check local chat. Try a different note on the Master Mode version and leave a floor blank to test silence. The build and unit tests passed.

**Dungeon Loadout Check (2.5.3).** Athen lists keybinds that activate loadouts. SkyBlockPv can view a profile's inventory. Odin, Devonian and BirdAddon list dungeon, item and waypoint helpers. Their published lists did not show a local comparison against a saved, slot-by-slot reference. Saved references include occupied hotbar and vanilla armor slots. The comparison uses the SkyBlock item ID when available and treats copies of the same ID as equivalent. It checks item identity, without comparing upgrades or stack counts.

Enable Dungeon Loadout Check in `/ka`, equip your gear, and use **Save current loadout** or `/ka loadout save`. Move a saved weapon or remove a saved armor piece, then use **Check current loadout** or `/ka loadout` to see the mismatch in local chat. Restore the gear and check again. The build and unit tests passed.

**Dungeon Session Stats (2.5.4).** Odin and Devonian list end-of-run stats and splits, Athen lists carry tracking, SkyBlockPv provides profile statistics, and BirdAddon focuses on M4. Their published lists did not show a local, cross-run summary of observed scores and S+ rates by floor for the current client session. Totals use the RNG Tracker's deduplicated score events. They are profile-specific and last until the game closes or the module is disabled.

Enable Dungeon Session Stats and RNG Tracker in `/ka`. Finish scored runs on one or more floors, then use **Show session stats** to check run counts, S+ rates and actual score averages and ranges. **Clear session stats** resets only the current profile's totals. The build and unit tests passed.

## Final verification

- Built `build/libs/kittenaddons-2.5.4.jar` and verified its embedded mod ID `kittenaddons`, version `2.5.4`, client environment and Cat Ears texture.
- `gradlew.bat build test runClientGameTest` passed. JUnit reported 67 tests with zero failures, errors or skips. The Cat Ears screenshot checks passed in the client game test.
- The four extra modules default off. Each module has a standalone feature commit and a separate patch-version bump. Git's three-way revert check passed for each feature commit.
- Work stopped after four extra modules to leave time for the final build, client test and revert checks. The live Hypixel checks above remain open, including damage source attribution, player versus NPC classification and the dungeon workflows.
