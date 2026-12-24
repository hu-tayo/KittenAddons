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

Pending.

## Final verification

Pending.
