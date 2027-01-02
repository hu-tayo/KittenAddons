# KittenAddons — Minecraft 26.2 / Fabric

A client-side cyan circle beneath your feet while holding Hyperion. The default outer radius is **6.3 blocks**, adjustable from **6.0 to 7.0**. The overlay follows your current position continuously, including before right-clicking.

The hit preview outlines nearby living mobs that intersect the configured range and shows a movable mob counter. Both update every client tick while holding a recognized Hyperion.

## Install

1. Install **Fabric Loader 0.20.1 or newer** for **Minecraft Java Edition 26.2**, using Java 25 or newer.
2. Install [Fabric API 0.161.2+26.2](https://modrinth.com/mod/fabric-api/versions?g=26.2) or a later Fabric API release explicitly compatible with 26.2.
3. Put `kittenaddons-2.5.9.jar` and the Fabric API jar in the `mods` folder of that Minecraft installation. Do not install the source ZIP or sources jar.
4. Launch the Fabric 26.2 profile, join Hypixel SkyBlock, and hold Hyperion in your main hand.
5. Press **H** or type **`/kittenaddons`** (or **`/ka`**) to open settings. Rebind H under Options → Controls → Key Binds → KittenAddons if another mod uses it.

## Module catalog (2.5.9)

All 17 modules from both development histories are retained. The new Codex modules are independently toggleable.

| Module | Description |
| --- | --- |
| Visual QoL | Click outside to close containers; close loadout/wardrobe after a manual switch. |
| FOV Changer | Configurable field of view and dynamic FOV. |
| Hyperion Overlay | Range ring, mob hit preview, counter, breakdown and casts HUD. |
| RNG Tracker | Tracked dungeon RNG progress and alerts. |
| Blood Rush Counter | Wither/blood-door progress HUD. |
| Ragnarock | Strength and buff timer, plus optional nearby damage and hit totals per ten-second cast window (teammates can contribute). |
| Miniboss Health HUD | Nearby displayed miniboss health. |
| Aim Lock | Optional miniboss and real F5/M5 Livid aim lock, including Auto Ice Spray settings. These automate aim or casting and may violate server rules; disabled by default. |
| Gyro Addons | Estimated range, count and highlights. |
| ESP | Optional F4/M4 Spirit Animal boxes, including through-block mode; server-rule risk. |
| Item Ability Cooldowns | Estimates cooldowns from observed uses and listed durations. |
| Power Orb Coverage | Detected orb coverage and countdown. |
| Cat Ears | Local player-model cosmetics, customizable colours, scope and size. |
| Dungeon Drop Streaks | Tracks runs between observed selected RNG drops by floor and profile. |
| Dungeon Floor Notes | Local floor-entry reminders. |
| Dungeon Loadout Check | Checks manually saved equipped-item identity. |
| Dungeon Session Stats | Summarizes observed scores and S+ rates by floor for the current session. |

## Controls

| Control | Effect |
| --- | --- |
| H, `/kittenaddons`, `/ka`, or `/hypeoverlay` | Open settings |
| Dungeons | Expand Hyperion Overlay or RNG Tracker and configure each module |
| Appearance | Configure the settings accent and key |
| Ring | Enable the ring, change radius, opacity and line width, and configure grounding and preview |
| Hit preview | Configure outlines, mob counting, filtering, breakdown and outline colour |
| Casts | Toggle remaining casts and set the red warning threshold |
| Colours | Choose ready, not-ready and mob breakdown colours using presets or hex values |
| HUD | Open the HUD editor to drag and resize the mob counter, breakdown, casts and RNG displays, or reset their positions and scales |
| `/kittenaddons hud`, `/ka hud`, or `/hypeoverlay hud` | Open the HUD editor directly |
| RNG Tracker | Configure the meter HUD, run messages, titles, sounds and text matching patterns |
| `/ka rng item <name>` | Show RNG progress for an item by name |
| Ragnarock | Configure Strength announcements, the buff timer, and cast diagnostics |
| `/kittenaddons toggle` | Enable/disable the ring |
| `/kittenaddons radius 6.3` | Set the total radius, between 6 and 7 blocks |
| `/kittenaddons preview` | Toggle a session-only preview, ignoring weapon/server filters |
| `/kittenaddons status` | Show current settings |
| Optional “Toggle radius ring” key binding | Toggle without opening chat; unbound by default |

Settings save to `config/kittenaddons/hyperion.json` and RNG progress to `config/kittenaddons/rng-meter.json`. On first launch after an upgrade, existing `config/hyperion-overlay.json` and `config/hyperion-rng-meter.json` are copied if the new files are missing. The originals are retained as backups. All existing `/hypeoverlay` subcommands are available through each alias. Remove the previous mod jar when upgrading. The radius slider adds 0.00–1.00 to the base six blocks. Type exact slider values in the adjacent field and press Enter or click away to apply. Hover over settings for tooltips. Preview still respects the master Ring switch and F1; it resets when you disconnect. To preview locally, enter a singleplayer world, enable Preview, and look slightly down or use third-person view. Close the settings screen to see the ring clearly. Looking straight down in first-person can put the entire six-block perimeter outside your field of view.

## What the circle means

This is an **approximate range guide**, not a hit or kill guarantee. The documented ability description gives a six-block range; the supplied community discussion disagrees about cube bounds, entity hitbox overlap, and the extra fraction of a block. The default +0.3 is a user-adjustable visual preference, not a verified server constant.

The ring follows the player's horizontal position, 0.035 blocks above the selected ground or foot-height plane. Its outer edge is the selected radius. It does not predict the position after teleporting, estimate mob health, check mana/cooldown/scroll readiness, or determine which bats will die. If the server uses an axis-aligned box, a circle cannot depict its corners or vertical extent. Calibrate against stationary mobs and the actual situation you play in.

The ring appears anywhere on Hypixel while holding a recognized Hyperion. With Ground to blocks ON (the default), the entire ring stays horizontal at the highest supporting collision surface directly under the player. It scans up to seven blocks downward, so jumping keeps the ring on the floor. It handles individual collision boxes, including slabs and stairs. If no ground is found within seven blocks, it falls back to foot height. Turning Ground to blocks OFF restores foot-height rendering. The ring does not bend around terrain along its perimeter. Terrain occludes it, and F1 hides it. First-person view shows only the part inside your camera's field of view. It is hidden while dead or spectating.

The RNG tracker detects dungeon context from chat, the sidebar and the optional Hypixel Mod API. Its matching patterns can be edited under RNG Tracker → Patterns.

Weapon detection first reads `HYPERION` from item custom data, including nested `ExtraAttributes`. When custom data has no item ID, it requires both the Hyperion name and Wither Impact/Implosion ability lore. It supports Hyperion specifically, not other Necron blade variants. A recognized but unscrolled Hyperion can still show the guide; the overlay is not an ability-readiness indicator.

The Hypixel filter recognizes `hypixel.net` and its subdomains, with an optional port. For a custom proxy address, turn “Hypixel only” off. Preview intentionally bypasses both filters and should be turned off for normal play.

Hit preview uses the same configured radius as the ring. From the player's actual feet, it checks the distance to each axis of a mob's bounding box, including touching edges. This creates a cubical range even though the ring draws a circle. Players, armor stands and dead entities are excluded. Hit preview respects the held-item and Hypixel filters, and its outlines and counter each have their own switch. The counter is anchored to a fraction of the screen dimensions and defaults to the right of the crosshair. Its position, scale, and outline color persist in the config.

## Ragnarock

Find **Ragnarock** under **Dungeons**. Cast and window tracking work across SkyBlock. Right-click with Ragnarock in your main hand to track the cast. The module announces the Strength bonus when the action bar changes from `CASTING IN` to `CASTING`. Use `%STRENGTH%` in either message and `&` colour codes in the local message. Party announcements are on by default and rate-limited to one per cast and one every 20 seconds. Hypixel handles party membership for `/pc`.

Enable **Buff timer** to see the ten-second countdown and use **Edit HUD** to position it. Enable **Debug logging** to capture incoming chat and action bars for six seconds after each Ragnarock right-click. Party send and skip outcomes are always recorded in `logs/latest.log` under `[RagDebug]`.

## Build and test

Use a **JDK 25** with `JAVA_HOME` set appropriately. Dependencies and Gradle download automatically on the first build.

```powershell
.\gradlew.bat build
.\gradlew.bat runClientGameTest
```

On Linux/macOS, use `chmod +x gradlew` and `./gradlew` instead. The installable jar is `build/libs/kittenaddons-2.5.9.jar`.

The build uses pinned Loom 1.17.21, Gradle 9.5.1, Loader 0.20.1, Fabric API 0.161.2+26.2, and Minecraft 26.2. It uses Fabric extraction/render events, Minecraft's depth-tested translucent quad pipeline for the ring, and vanilla entity outline render states for the hit preview. The counter uses Fabric's HUD element registry.

Unit tests cover configuration limits, corrupt files, persistence, closed ring geometry, and server filtering. The separate client game-test mod checks item recognition, launches a local world, and captures first-person, third-person, hidden-ring, and settings screenshots. Test code is excluded from the distributable jar. See `VALIDATION.md` for the checks actually run on this release and remaining limitations.

## References

- [Fabric's Minecraft 26.2 development notes](https://fabricmc.net/2026/06/15/262.html)
- [Fabric's 26.2 example project](https://github.com/FabricMC/fabric-example-mod/tree/26.2)
- [Fabric 26.2 rendering API and examples](https://github.com/FabricMC/fabric/tree/26.2/fabric-rendering-v1)
- [Wither Impact ability description](https://hypixelskyblock.minecraft.wiki/w/Necron%27s_Blade_Scrolls)
- The community discussion supplied in the request, used for the adjustable +0.3 default.

Independent project; not affiliated with Mojang, Microsoft, Hypixel, or FabricMC.


## Combat modules (2.4.1)

Enable the four new modules under Dungeons in the settings GUI. They are off by default
and use the shared HUD editor (`/ka hud`). All are passive and limited to Hypixel.
- **Miniboss Health HUD:** reads nearby named entities with a SkyBlock heart health label;
  shows numeric HP and distance, and a bar only when maximum HP is actually provided.
- **Gyro Addons:** estimates Gravity Storm targets around the block under the
  crosshair using a configurable spherical hitbox check (default radius 8, reach 25).
  Ignores invisible mobs, players and armor stands.
- **Item Ability Cooldowns:** reads ability names and durations from the currently held
  item's lore; tracks matching personal server mana-spend action bars or use messages.
  It does not predict successful casts from clicks or track passive cooldowns whose
  start is not exposed via a supported confirmation. Ability durations are estimated.
- **Power Orb Coverage:** reads active Radiant, Mana Flux, Overflux and Plasmaflux
  named timer entities. Draws an adjustable depth-tested circle grounded to the block
  surface (18 blocks by default); optionally follows terrain. The HUD shows the
  strongest detected orb in estimated range and its observed countdown. It cannot
  confirm the server's per-player buff selection, so the HUD says "in range".

Detection depends on client-visible server data. The modules need live Hypixel
validation against actual nametag and chat formats, and the Gyro range may need calibration.

### 2.4.1 additions

- Gyro Addons shares one estimated target set between its mob count and
  depth-tested target highlights. Toggle counter, ring and boxes independently.
- ESP: independently configurable Spirit Bull, Wolf, Sheep, Rabbit, Chicken
  and Bat boxes during F4/M4 Thorn. The module is disabled by default; its
  through-block mode is optional and enabled by default. It detects the floor
  from the scoreboard and Thorn from boss chat or matched spirit animal labels.
  No input is automated. Live server testing is still needed, especially for
  the exact boss and entity detection formats.

### 2.4.2 additions

General → Visual QoL → Auto close menus: independent Auto Close Loadout and Auto Close Wardrobe settings. Both are off by default. A manual left-click on a selectable slot arms the feature; the same slot must be reported equipped by the server before the screen closes. Editing or unrecognized menus remain open.

### 2.4.3 additions

Dungeons → Aim Lock (disabled by default). Hold G (rebindable) to acquire a named miniboss near the crosshair or track the ceiling-colour matched real Livid on F5 and M5. Release to unlock. The controller only changes view rotation; attacks remain manual. A clear ray to an exposed portion of the target hitbox is preferred, but server beam collision may differ. Automated view rotation may violate Hypixel rules.

### 2.4.4 additions

Aim Lock → F5/M5 Auto Ice Spray: select the Ice Spray Wand and set the main weapon slot (1–9). After the opening immunity and once the real Livid is in range, the mod aims the spray and switches to that slot as soon as it sends the cast. The feature is disabled by default and can require the aim-lock key. It uses the observed negative-ID server ping tick signal documented by Devonian (340 ticks by default, from the opening dialogue, configurable from 200 to 600), a seven-block ability range and a five-second cooldown. Unknown fight start or ambiguous clone identity suppresses casts. Automatic gameplay may violate Hypixel rules.

### Local chat and HUD customization (2.5.5)

All mod-generated local chat notices share a configurable prefix. The default is `&d&lka &7» ` (bold light purple, gray separator) followed by white text, e.g. `ka » Rag window: 16.3B damage (43 hits)`. Open `/ka` → **Appearance** → **Local chat** to set the prefix, default message colour, and individual templates. Use `{message}` to preserve the original notification, or `{damage}` and `{hits}` for Ragnarock window results. Blank templates suppress the corresponding local notice. Existing RNG and Ragnarock strength templates remain under their modules, with shipped defaults migrated to unprefixed white bodies; custom text is preserved. Party announcements and server messages are unchanged.

Under **Appearance → HUD appearance**, edit each HUD's text using `{text}`, change the counter/casts/Ragnarock/RNG colours, mob separator, RNG bar and shadow, and edit positions and scales using the existing HUD editor. Blood Rush's own text templates and combat/mob colour settings remain in their module settings. Text customizations apply to both HUD rendering and editor measurements.

### Menu auto-close fix (2.5.6)

Enable both toggles in `/ka` → General → Visual QoL → Auto close menus. Loadouts now also wait for the matching server confirmation (e.g. `You equipped Loadout 2!`), including named power loadouts such as `SIGHTED`, `SILKY`, `FORT` and `BIZARRE`. Wardrobe needs no chat: it waits for the selected slot to become equipped in server menu data or a newly equipped armour identity after the manual click. On ambiguous menus, other slot updates, right clicks, stale menus, or no confirmation before timeout, the screen remains open. No clicks or equipment actions are automated.
