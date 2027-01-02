# KittenAddons project guidance

- KittenAddons (mod ID `kittenaddons`, version 2.0.0) is a client-only Fabric mod for Hypixel SkyBlock on Minecraft 26.2; Java 25, unobfuscated Mojang names.
- Build with `gradlew build` (`.\gradlew.bat build` on Windows). Install `build/libs/kittenaddons-2.0.0.jar`. Run `gradlew.bat build runClientGameTest` for unit and client game tests.

## Features and code

- Adjustable Hyperion range ring and ground tracking: `OverlayRenderer`, `RingGeometry`.
- Mob hit preview and outlines: `HitPreview`, `HitBoxRenderer`; hit counter and breakdown: `HitCounterHud`, `MobBreakdownHud`.
- Remaining casts from mana and item lore: `CastsHud`, `ManaTextParser`, `mixin/ActionBarPacketMixin`.
- Weapon and server detection: `HyperionDetector`, `ServerAddress`; controls and registration: `KittenAddonsClient`.
- RNG tracking: `RngMeterTracker`, `RngMeterParser`, `RngRunState`, `RngClaim`, `RngMeterHud` and `HypixelLocationListener`.
- Persistent settings and screens: `OverlayConfig`, `RngSettings`, `ConfigMigration`, `KittenAddonsScreen` and `HitCounterEditor`.
- Configuration lives in `config/kittenaddons/hyperion.json` and `config/kittenaddons/rng-meter.json`. On upgrade, copy legacy JSON files only when their destinations are absent. Keep the original files as backups.
- Commands: `/kittenaddons`, `/ka` and legacy `/hypeoverlay`. The settings key defaults to H.

Classes are under `src/client/java/dev/kittenaddons` or `src/main/java/dev/kittenaddons`.

## Module pattern

- Register modules and their settings in `Modules`, using the `Module` metadata and typed settings. Categories populate the sidebar automatically; settings carry a section, label, tooltip and config-backed getter/setter.
- `KittenAddonsScreen` renders module cards and typed settings, with search and scrolling. Feature implementation belongs in the existing rendering, HUD and tracker classes.
- Each module has a persistent master switch independent of its individual feature settings. Gate render, tick and packet/chat handler entry points with that switch; clear transient feature state on disable while preserving stored settings and RNG data. Shared SkyBlock profile identity stays current independently of the RNG master switch so re-enabling the tracker selects the correct profile.

## Hypixel quirks

- The action bar has no ✎ symbol. Mana is the number pair immediately after `§b`, e.g. `§b4,990/4,990`; numbers contain commas.
- Ignore invisible bats at dungeon wither/blood doors using `entity.isInvisible()`.
- Read Wither Impact mana cost from item lore (`Mana Cost`); the user's blade costs 270.
- A mob is hit when its bounding box edge is within the radius on all three axes; radius is 6 + offset.

## Rules

- Visual only: no automatic clicks, casts, or movement.
- Keep changes minimal and follow existing code style.
- Run the build after changes.
- After each tested update, push to `main` and publish a versioned GitHub release with the installable jar.
