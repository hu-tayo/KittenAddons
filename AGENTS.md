# Project guidance

- Client-only Fabric mod for Hypixel SkyBlock on Minecraft 26.2; Java 25, unobfuscated Mojang names.
- Build with `gradlew build` (`.\gradlew.bat build` on Windows). Install the jar in `build/libs`, not the `-sources` jar.

## Features and code

- Adjustable Hyperion range ring and ground tracking: `OverlayRenderer`, `RingGeometry`.
- Mob hit preview and outlines: `HitPreview`, `mixin/LevelExtractorMixin`; hit counter and breakdown: `HitCounterHud`, `MobBreakdownHud`.
- Remaining casts from mana and item lore: `CastsHud`, `ManaTextParser`, `mixin/ActionBarPacketMixin`.
- Weapon and server detection: `HyperionDetector`, `ServerAddress`; controls and registration: `HyperionOverlayClient`.
- Persistent settings and screens: `OverlayConfig`, `OverlaySettingsScreen`, `HitPreviewSettingsScreen`, color screens, and `HitCounterEditor`.

Classes are under `src/client/java/dev/hyperionoverlay` or `src/main/java/dev/hyperionoverlay`.

## Hypixel quirks

- The action bar has no ✎ symbol. Mana is the number pair immediately after `§b`, e.g. `§b4,990/4,990`; numbers contain commas.
- Ignore invisible bats at dungeon wither/blood doors using `entity.isInvisible()`.
- Read Wither Impact mana cost from item lore (`Mana Cost`); the user's blade costs 270.
- A mob is hit when its bounding box edge is within the radius on all three axes; radius is 6 + offset.

## Rules

- Visual only: no automatic clicks, casts, or movement.
- Keep changes minimal and follow existing code style.
- Run the build after changes.
