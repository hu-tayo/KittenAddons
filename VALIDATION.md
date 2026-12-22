# Release validation — 1.1.0

Validated on 22 December 2026 with Minecraft 26.2, Fabric Loader 0.20.1, Fabric API 0.161.2+26.2, Temurin JDK 25.0.3, Gradle 9.5.1 and Loom 1.17.21.

Final command: `gradlew.bat build runClientGameTest` — **BUILD SUCCESSFUL**.

## Passed

- Six JUnit tests, zero failures/errors: invalid/non-finite configuration bounds, saving/reloading, preserving corrupt input on load, missing/older configuration defaults, closed ring geometry, and Hypixel hostname matching.
- Actual Minecraft client startup and local integrated-world test on Windows with an NVIDIA RTX 3050 / OpenGL backend.
- Six item-recognition assertions: empty item, name-only false positive, name plus ability lore, incorrect authoritative ID, direct HYPERION ID, nested ExtraAttributes ID.
- Screenshot pixel assertions: cyan ring visible in third-person preview, first-person preview, and with a synthetic held Hyperion; absent after preview is disabled and after switching to an empty hand.
- Settings screen renders and its Done button closes it successfully. Screenshots were also visually inspected during development.
- Packaged jar contains the client entrypoint, configuration, geometry, detection, rendering, settings, translations and MIT license. Test code is excluded. Metadata targets Minecraft 26.2 and requires Java 25, Loader 0.20.1+ and Fabric API 0.161.2+26.2+.

## Not established by these checks

- No live Hypixel session or real Hyperion item was used. Synthetic item data tests verify the supported data layouts, not every future server/protocol translation.
- Hypixel's precise damage shape, vertical extent and entity-overlap rules have not been independently measured. The 6.3-block default is an adjustable approximation. The overlay does not predict a teleport landing position or whether damage kills a mob.
- Vulkan, Sodium, Iris, shaders, other modpacks and other operating systems were not tested.
- Not every GUI slider/keybinding interaction or client command was exercised automatically. Compilation and the screen smoke test do not prove every interaction.

The local development client logs contain expected unauthenticated Realms/profile-service messages and a Fabric test-default anisotropic-filtering warning. These did not prevent world loading, screenshots, assertions, or a successful test exit.

These checks provide concrete build and rendering evidence; they are not a guarantee of zero bugs or exact server hit detection.

Grounding update: build and runClientGameTest passed. Corrected fixtures verify floor height 100, raised surface 103 from feet at 104, lower surface 97 through an open column, and isolation from adjacent raised blocks. Ring rendering with grounding disabled and settings rendering also passed. Grounding keeps one horizontal plane under the player, with a seven-block downward limit.

