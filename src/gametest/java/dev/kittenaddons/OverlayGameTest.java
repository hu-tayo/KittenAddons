package dev.kittenaddons;

import java.util.List;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import org.lwjgl.glfw.GLFW;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class OverlayGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            var modules = Modules.create();
            var names = modules.stream().map(module -> module.name).toList();
            var expected = java.util.Set.of("Aim Lock", "Blood Rush Counter", "Cat Ears",
                    "Dungeon Drop Streaks", "Dungeon Floor Notes", "Dungeon Loadout Check",
                    "Dungeon Session Stats", "ESP", "FOV Changer", "Gyro Addons", "Hyperion Overlay",
                    "Item Ability Cooldowns", "Miniboss Health HUD", "Power Orb Coverage", "RNG Tracker",
                    "Ragnarock", "Visual QoL");
            check(names.size() == expected.size() && new java.util.HashSet<>(names).equals(expected),
                    "Merged module registry differs: " + names);
            var aim = modules.stream().filter(module -> module.name.equals("Aim Lock")).findFirst().orElseThrow();
            check(aim.settings.stream().anyMatch(setting -> setting.info().name().equals("Auto Ice Spray")),
                    "Existing Ice Spray setting was lost in the merge");
            var rag = modules.stream().filter(module -> module.name.equals("Ragnarock")).findFirst().orElseThrow();
            check(rag.settings.stream().anyMatch(setting -> setting.info().name().equals("Show Rag window damage")),
                    "Ragnarock window setting was lost in the merge");
            var old = KittenAddonsClient.config;
            try {
                KittenAddonsClient.config = new OverlayConfig();
                var appearance = Modules.appearance();
                check(appearance.stream().anyMatch(setting -> setting.info().name().equals("Chat prefix")), "Missing chat prefix setting");
                check(appearance.stream().anyMatch(setting -> setting.info().name().equals("Mob counter HUD text")), "Missing HUD text setting");
                var message = LocalNotifications.component("Rag window: 16.3B damage (43 hits)");
                check(message.getString().equals("ka » Rag window: 16.3B damage (43 hits)"), "Incorrect local chat prefix");
                var styled = new java.util.ArrayList<String>();
                message.visit((style, text) -> {
                    if (!text.isEmpty()) styled.add(text + ":" + style.getColor().getValue() + ":" + style.isBold());
                    return java.util.Optional.empty();
                }, net.minecraft.network.chat.Style.EMPTY);
                check(styled.contains("ka :" + 0xFF55FF + ":true"), "Prefix must be bold pink: " + styled);
                check(styled.contains("» :" + 0xAAAAAA + ":false"), "Separator must be gray: " + styled);
                check(styled.contains("Rag window: 16.3B damage (43 hits):" + 0xFFFFFF + ":false"), "Body must reset to white: " + styled);
                KittenAddonsClient.config.hudText.formats.put(HudTextSettings.Element.COUNTER, "Targets: {text}");
                var sample = HitCounterHud.bounds(mc.font,"12 mobs",854,480);
                check(sample.width() > HitCounterHud.bounds(mc.font,"12 mobs",854,480,.54,.5,1).width(), "Custom text not measured by HUD editor");
            } finally { KittenAddonsClient.config = old; }
            try {
                Class.forName("dev.kittenaddons.HitBoxRenderer", true, HitBoxRenderer.class.getClassLoader());
            } catch (ClassNotFoundException ex) {
                throw new AssertionError("Hit box renderer missing", ex);
            }
        });
        try (var world = context.worldBuilder().create()) {
            testItemDetection(context);
            testHitGeometry();
            world.getServer().runCommand("fill -12 99 -12 12 99 12 minecraft:stone");
            world.getServer().runCommand("fill 2 100 0 3 102 1 minecraft:stone");
            world.getServer().runCommand("fill -3 94 -3 -2 96 -2 minecraft:stone");
            world.getServer().runCommand("fill -3 97 -3 -2 100 -2 minecraft:air");
            world.getServer().runCommand("tp @a 0.5 100 0.5 0.5 65");
            context.runOnClient(mc -> {
                KittenAddonsClient.config = new OverlayConfig();
                KittenAddonsClient.preview = true;
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            });
            world.getConnection().waitForChunksRender();
            context.waitTicks(20);
            check(cyanPixels(context.takeScreenshot("hyperion-ring-third-person")) > 200, "No visible third-person ring");
            context.runOnClient(mc -> {
                var groundedPlayer = mc.player;
                var groundedPos = groundedPlayer.position();
                double groundY = OverlayRenderer.findGround(mc.level, groundedPos, groundedPlayer.getBbHeight(), groundedPlayer.getBbWidth(), 6.3);
                check(Math.abs(groundY - 100.0) < 1e-6, "Ground mode missed supporting floor: " + groundY);
                var raisedBlock = new net.minecraft.core.BlockPos(2, 100, 0);
                check(mc.level.getBlockState(raisedBlock).blocksMotion(), "Raised test block not present");
                double raisedY = OverlayRenderer.findGround(mc.level, new net.minecraft.world.phys.Vec3(2.5, 104.0, 0.5),
                        groundedPlayer.getBbHeight(), groundedPlayer.getBbWidth(), 6.3);
                check(Math.abs(raisedY - 103.0) < 1e-6, "Ground mode missed raised block top: " + raisedY);
                double lowerY = OverlayRenderer.findGround(mc.level, new net.minecraft.world.phys.Vec3(-2.5, 98, -2.5),
                        groundedPlayer.getBbHeight(), groundedPlayer.getBbWidth(), 6.3);
                check(Math.abs(lowerY - 97.0) < 1e-6, "Ground mode missed lower platform: " + lowerY);
                check(Math.abs(OverlayRenderer.findGround(mc.level, new net.minecraft.world.phys.Vec3(0.5, 100, 0.5),
                        groundedPlayer.getBbHeight(), groundedPlayer.getBbWidth(), 6.3) - 100.0) < 1e-6,
                        "Nearby unrelated blocks changed ground height");
                KittenAddonsClient.config.groundToBlocks = false;
            });
            context.waitTicks(2);
            check(cyanPixels(context.takeScreenshot("hyperion-ring-grounding-disabled")) > 200, "Ring disappeared when ground mode was disabled");
            context.runOnClient(mc -> KittenAddonsClient.config.groundToBlocks = true);
            world.getServer().runCommand("tp @a 0.5 100 0.5 0 20");
            context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
            context.waitTicks(5);
            check(cyanPixels(context.takeScreenshot("hyperion-ring-first-person")) > 200, "No visible first-person ring");
            context.runOnClient(mc -> KittenAddonsClient.config.hyperionModuleEnabled = false);
            context.waitTicks(3);
            check(cyanPixels(context.takeScreenshot("kittenaddons-module-disabled")) == 0, "Disabled module rendered ring");
            context.runOnClient(mc -> KittenAddonsClient.config.hyperionModuleEnabled = true);
            context.waitTicks(3);
            check(cyanPixels(context.takeScreenshot("kittenaddons-module-reenabled")) > 200, "Re-enabled module lost ring settings");
            context.runOnClient(mc -> KittenAddonsClient.preview = false);
            context.waitTicks(5);
            check(cyanPixels(context.takeScreenshot("hyperion-ring-hidden")) == 0, "Stale ring after preview off");

            // Test the actual held-item path as well as preview, using a synthetic SkyBlock item.
            context.runOnClient(mc -> {
                KittenAddonsClient.config.hypixelOnly = false;
                var tag = new CompoundTag();
                tag.putString("id", "HYPERION");
                var sword = new ItemStack(Items.IRON_SWORD);
                sword.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
                sword.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Mana Cost: 270"))));
                mc.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sword);
            });
            context.waitTicks(5);
            check(cyanPixels(context.takeScreenshot("hyperion-ring-held-item")) > 200, "Held Hyperion did not show ring");
            context.runOnClient(mc -> check(HitPreview.count(mc) >= 0, "Hit preview did not activate with held Hyperion"));
            // The dedicated action bar packet bypasses Fabric's GAME event.
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().forEach(player ->
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket(
                            Component.literal("\u00a764,222/3,847     \u00a7a872     \u00a7b1,234/2,000 \u00a735")))));
            context.waitFor(mc -> CastsHud.castsRemaining() == 4, 100);
            // Cancellation by another Fabric listener must not prevent reading the raw overlay packet.
            var cancelledOverlay = Component.literal("810/2,000\u270e Mana (casts test)");
            net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.ALLOW_GAME.register(
                    (message, overlay) -> !overlay || !message.getString().equals(cancelledOverlay.getString()));
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().forEach(player ->
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundSystemChatPacket(cancelledOverlay, true))));
            context.waitFor(mc -> CastsHud.castsRemaining() == 3, 100);
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().forEach(player ->
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket(
                            Component.literal("Health ").append(Component.literal("1,350/2,000")
                                    .withStyle(net.minecraft.ChatFormatting.AQUA))))));
            context.waitFor(mc -> CastsHud.castsRemaining() == 5, 100);
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().forEach(player ->
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket(Component.empty()))));


            world.getServer().runCommand("summon minecraft:cow 0.5 100 4.5 {NoAI:1b,Tags:[\"hype_test_hit\"]}");
            world.getServer().runCommand("summon minecraft:cow 0.5 100 8.5 {NoAI:1b,Tags:[\"hype_test_miss\"]}");
            world.getServer().runCommand("summon minecraft:armor_stand -2.5 100 3.5 {Tags:[\"hype_test_stand\"]}");
            world.getServer().runCommand("summon minecraft:pig -1.5 100 3.5 {NoAI:1b,Tags:[\"hype_test_pig\"]}");
            context.waitTicks(10);
            context.runOnClient(mc -> {
                var entities = mc.level.entitiesForRendering();
                int outlines = 0;
                for (var entity : entities) {
                    if (HitPreview.shouldOutline(entity)) {
                        check(!(entity instanceof net.minecraft.world.entity.decoration.ArmorStand), "Armor stand counted as a hit");
                        outlines++;
                    }
                }
                check(outlines == 1 && HitPreview.count(mc) == 1, "Expected one nearby cow, excluding the distant cow and armor stand");
                KittenAddonsClient.config.hitOutlines = false;
                check(HitPreview.count(mc) == outlines, "Disabling outlines disabled counter");
                for (var entity : entities) check(!HitPreview.shouldOutline(entity), "Outline toggle ignored");
                KittenAddonsClient.config.hitOutlines = true;
            });
            context.runOnClient(mc -> KittenAddonsClient.config.mobFilter = false);
            context.waitTicks(2);
            context.runOnClient(mc -> {
                int outlined = 0;
                for (var entity : mc.level.entitiesForRendering()) {
                    if (HitPreview.shouldOutline(entity)) outlined++;
                }
                check(HitPreview.count(mc) == 2 && outlined == 2, "Filter off should include cow and pig");
                KittenAddonsClient.config.allowedMobTypes = new java.util.ArrayList<>(List.of("minecraft:pig"));
                KittenAddonsClient.config.mobFilter = true;
            });
            context.waitTicks(2);
            context.runOnClient(mc -> {
                check(HitPreview.count(mc) == 1, "Edited allowed list should include only the pig");
                for (var entity : mc.level.entitiesForRendering()) {
                    if (HitPreview.shouldOutline(entity)) {
                        check(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())
                                .toString().equals("minecraft:pig"), "Edited allowed list did not control outlines");
                    }
                }
                KittenAddonsClient.config.allowedMobTypes = new OverlayConfig().allowedMobTypes;
            });
            context.waitTicks(2);
            context.takeScreenshot("hyperion-hit-preview");
            context.runOnClient(mc -> mc.player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY));
            context.waitTicks(5);
            check(cyanPixels(context.takeScreenshot("hyperion-ring-item-switched")) == 0, "Switching items left a stale ring");
            context.runOnClient(mc -> check(HitPreview.count(mc) == -1, "Switching items left a stale counter"));
            context.runOnClient(mc -> KittenAddonsClient.config.hypixelOnly = true);
            context.setScreen(KittenAddonsScreen::new);
            context.waitTicks(5);
            context.takeScreenshot("kittenaddons-settings");
            context.clickScreenButton("Toggle Hyperion Overlay");
            context.runOnClient(mc -> check(!KittenAddonsClient.config.hyperionModuleEnabled && KittenAddonsClient.config.enabled,
                    "Master switch changed the underlying ring setting"));
            context.clickScreenButton("Toggle Hyperion Overlay");
            context.clickScreenButton("Toggle RNG Tracker");
            context.runOnClient(mc -> check(!KittenAddonsClient.config.rng.enabled && KittenAddonsClient.config.rng.hud,
                    "RNG master switch changed the underlying HUD setting"));
            context.clickScreenButton("Toggle RNG Tracker");
            context.clickScreenButton("Hyperion Overlay");
            context.runOnClient(mc -> check(mc.gui.screen().children().stream()
                    .filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast)
                    .anyMatch(w -> w.getMessage().getString().equals("Ring")), "Module card did not expand inline"));
            context.takeScreenshot("kittenaddons-hyperion-expanded");
            context.clickScreenButton("Hyperion Overlay");
            search(context, "radius offset");
            context.runOnClient(mc -> {
                var screen = mc.gui.screen();
                var config = KittenAddonsClient.config;
                var radius = field(screen, "Radius offset");
                clickField(screen, radius);
                radius.setValue("0.53");
                screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_ENTER, 0, 0));
                check(config.extraRadius == 0.53 && radius.getValue().equals("0.53"), "Typed radius did not apply");
                radius.setValue("1.5");
                screen.mouseClicked(new MouseButtonEvent(0, 0, new MouseButtonInfo(0, 0)), false);
                check(config.extraRadius == 1.0 && radius.getValue().equals("1.00"), "Radius was not clamped on click away");
                clickField(screen, radius);
                radius.setValue("invalid");
                screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_ENTER, 0, 0));
                check(config.extraRadius == 1.0 && radius.getValue().equals("1.00"), "Invalid radius was not reverted");

                var slider = screen.children().stream().filter(AbstractSliderButton.class::isInstance)
                        .map(AbstractSliderButton.class::cast).findFirst().orElseThrow();
                screen.mouseClicked(new MouseButtonEvent(slider.getX() + 4, slider.getY() + 10, new MouseButtonInfo(0, 0)), false);
                check(config.extraRadius == 0 && radius.getValue().equals("0.00"), "Slider did not update radius field");
                screen.mouseReleased(new MouseButtonEvent(slider.getX() + 4, slider.getY() + 10, new MouseButtonInfo(0, 0)));
            });
            search(context, "Opacity");
            context.runOnClient(mc -> {
                var screen = mc.gui.screen();
                var config = KittenAddonsClient.config;
                var opacity = field(screen, "Opacity");
                clickField(screen, opacity);
                opacity.setValue("0");
                screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_ENTER, 0, 0));
                check(config.opacity == 0, "Zero opacity was not accepted");
            });
            context.clickScreenButton("Done");
            context.waitForScreen(null);
            context.setScreen(KittenAddonsScreen::new);
            search(context, "Hit preview");
            context.waitTicks(2);
            context.takeScreenshot("hyperion-hit-settings");
            search(context, "Red warning threshold");
            context.clickScreenButton("+");
            context.runOnClient(mc -> check(KittenAddonsClient.config.castsWarningThreshold == 3, "Casts threshold increment failed"));
            context.clickScreenButton("−");
            context.runOnClient(mc -> check(KittenAddonsClient.config.castsWarningThreshold == 2, "Casts threshold decrement failed"));
            search(context, "Ring ready");
            context.takeScreenshot("hyperion-colour-settings");
            context.clickScreenButton("Ring ready");
            context.takeScreenshot("hyperion-colour-picker");
            context.clickScreenButton("#FF5555");
            context.runOnClient(mc -> {
                var hex = field(mc.gui.screen(), "Hex colour");
                check(KittenAddonsClient.config.readyColor == 0xFF5555 && hex.getValue().equals("#FF5555"), "Preset did not update hex colour");
                hex.setValue("#123ABC");
                check(KittenAddonsClient.config.readyColor == 0x123ABC, "Valid hex colour did not apply");
                hex.setValue("#123ABG");
                check(KittenAddonsClient.config.readyColor == 0x123ABC, "Invalid hex colour overwrote the previous colour");
            });
            context.clickScreenButton("Done");
            search(context, "Colours");
            context.runOnClient(mc -> {
                var screen = mc.gui.screen();
                int originalWidth = screen.width, originalHeight = screen.height;
                screen.resize(320, 180);
                check(screen.children().stream().map(AbstractWidget.class::cast)
                        .allMatch(w -> w.getX() >= 0 && w.getY() >= 0 && w.getRight() <= screen.width && w.getBottom() <= screen.height),
                        "Settings widgets exceeded the resized screen");
                for (int i = 0; i < 30; i++) screen.mouseScrolled(160, 90, 0, -1);
                check(screen.children().stream().map(AbstractWidget.class::cast)
                        .anyMatch(w -> w.getMessage().getString().equals("Separator")), "Scrolling did not reveal the final colour");
                screen.resize(originalWidth, originalHeight);
            });
            search(context, "Default score per run");
            context.runOnClient(mc -> {
                var screen = mc.gui.screen();
                var config = KittenAddonsClient.config.rng;
                check(config.enabled && config.hud && config.dungeonOnly && config.chat && config.fullSound,
                        "RNG settings defaults are incorrect");
                var score = field(screen, "Default score per run");
                clickField(screen, score);
                score.setValue("280");
                screen.keyPressed(new KeyEvent(GLFW.GLFW_KEY_ENTER, 0, 0));
                check(config.defaultScore == 280, "Default RNG score did not update");
            });
            search(context, "Normal message");
            context.runOnClient(mc -> {
                var screen = mc.gui.screen();
                var config = KittenAddonsClient.config.rng;
                var template = field(screen, "Normal message");
                template.setValue("&a{item} {runs}");
                check(config.normalMessage.equals("&a{item} {runs}"), "RNG template edit did not apply");
                var reset = screen.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast)
                        .filter(widget -> widget.getY() == template.getY() && widget.getMessage().getString().equals("Reset to default"))
                        .findFirst().orElseThrow();
                var click = new MouseButtonEvent(reset.getX() + 2, reset.getY() + 2, new MouseButtonInfo(0, 0));
                screen.mouseClicked(click, false);
                screen.mouseReleased(click);
                check(config.normalMessage.equals(RngSettings.NORMAL_MESSAGE), "RNG template reset did not apply");
            });
            search(context, "Full message");
            context.runOnClient(mc -> {
                var screen = mc.gui.screen();
                var config = KittenAddonsClient.config.rng;
                var full = field(screen, "Full message");
                full.setValue("");
                check(config.fullMessage.isEmpty(), "Full RNG message could not be disabled");
                check(RngMeterTracker.formatted("&6&lFull &eitem &r{unknown}").getString().equals("Full item {unknown}"),
                        "RNG chat formatting did not preserve message text");
            });
            search(context, "menuTitle");
            context.runOnClient(mc -> {
                var pattern = field(mc.gui.screen(), "menuTitle");
                pattern.setValue("Custom RNG Meter");
                check(KittenAddonsClient.config.rng.patterns.get("menuTitle").equals("Custom RNG Meter"),
                        "Pattern input did not update settings");
                pattern.setValue(RngSettings.defaultPatterns().get("menuTitle"));
            });
            search(context, "Accent colour");
            context.clickScreenButton("Accent colour");
            context.runOnClient(mc -> field(mc.gui.screen(), "Hex colour").setValue("#AA55FF"));
            context.clickScreenButton("Done");
            context.runOnClient(mc -> check(KittenAddonsClient.config.accentColor == 0xAA55FF, "Accent colour did not update"));
            search(context, "Edit HUD");
            context.clickScreenButton("Edit HUD");
            context.waitTicks(2);
            context.takeScreenshot("hyperion-counter-editor");
            context.runOnClient(mc -> {
                var editor = (HitCounterEditor) mc.gui.screen();
                var bounds = HitCounterHud.bounds(mc.font, "12 mobs", editor.width, editor.height);
                var button = new net.minecraft.client.input.MouseButtonInfo(0, 0);
                var click = new net.minecraft.client.input.MouseButtonEvent(bounds.x() + 1, bounds.y() + 1, button);
                check(editor.mouseClicked(click, false), "Counter did not accept a drag");
                var moved = new net.minecraft.client.input.MouseButtonEvent(editor.width * 0.25 + 1,
                        editor.height * 0.75 - bounds.height() / 2.0 + 1, button);
                check(editor.mouseDragged(moved, moved.x() - click.x(), moved.y() - click.y()), "Counter did not move");
                check(editor.mouseReleased(moved), "Counter did not end drag");
                var config = KittenAddonsClient.config;
                check(Math.abs(config.counterX - 0.25) < 1e-6 && Math.abs(config.counterY - 0.75) < 1e-6,
                        "Counter did not store normalized coordinates");
                check(editor.mouseScrolled(moved.x(), moved.y(), 0, 2), "Counter did not accept scroll resize");
                check(config.counterScale == 1.2, "Counter scale did not update");
                var rng = RngMeterHud.bounds(mc.font, RngMeterHud.SAMPLE, editor.width, editor.height);
                var rngClick = new MouseButtonEvent(rng.x() + 1, rng.y() + 1, button);
                var rngMoved = new MouseButtonEvent(editor.width * 0.1 + 1,
                        editor.height * 0.65 - rng.height() / 2.0 + 1, button);
                check(editor.mouseClicked(rngClick, false), "RNG HUD did not accept a drag");
                check(editor.mouseDragged(rngMoved, rngMoved.x() - rngClick.x(), rngMoved.y() - rngClick.y()), "RNG HUD did not move");
                check(editor.mouseReleased(rngMoved), "RNG HUD did not end drag");
                check(Math.abs(config.rng.x - 0.1) < 1e-6 && Math.abs(config.rng.y - 0.65) < 1e-6,
                        "RNG HUD did not store normalized coordinates");
                check(editor.mouseScrolled(rngMoved.x(), rngMoved.y(), 0, 2), "RNG HUD did not accept scroll resize");
                check(config.rng.scale == 1.2, "RNG HUD scale did not update");
                var blood = BloodRushHud.bounds(mc.font, BloodRushHud.sample(), editor.width, editor.height);
                var bloodClick = new MouseButtonEvent(blood.x() + 1, blood.y() + 1, button);
                var bloodMoved = new MouseButtonEvent(editor.width * 0.2 + 1,
                        editor.height * 0.35 - blood.height() / 2.0 + 1, button);
                check(editor.mouseClicked(bloodClick, false), "Blood Rush HUD did not accept a drag");
                check(editor.mouseDragged(bloodMoved, bloodMoved.x() - bloodClick.x(), bloodMoved.y() - bloodClick.y()),
                        "Blood Rush HUD did not move");
                check(editor.mouseReleased(bloodMoved), "Blood Rush HUD did not end drag");
                check(Math.abs(config.bloodRush.x - 0.2) < 1e-6 && Math.abs(config.bloodRush.y - 0.35) < 1e-6,
                        "Blood Rush HUD did not store normalized coordinates");
                check(editor.mouseScrolled(bloodMoved.x(), bloodMoved.y(), 0, 2), "Blood Rush HUD did not accept scroll resize");
                check(config.bloodRush.scale == 1.2, "Blood Rush HUD scale did not update");
            });
            context.waitTicks(2);
            context.takeScreenshot("hyperion-counter-editor-moved");
            context.clickScreenButton("Done");
            search(context, "Reset positions & scale");
            context.clickScreenButton("Reset positions & scale");
            context.runOnClient(mc -> {
                var config = KittenAddonsClient.config;
                var defaults = new OverlayConfig();
                check(config.counterX == defaults.counterX && config.counterY == defaults.counterY
                        && config.counterScale == defaults.counterScale, "HUD reset did not restore the counter");
                check(config.rng.x == defaults.rng.x && config.rng.y == defaults.rng.y
                        && config.rng.scale == defaults.rng.scale, "HUD reset did not restore the RNG meter");
                check(config.bloodRush.x == defaults.bloodRush.x && config.bloodRush.y == defaults.bloodRush.y
                        && config.bloodRush.scale == defaults.bloodRush.scale, "HUD reset did not restore Blood Rush");
            });
            context.clickScreenButton("Reset");
            context.clickScreenButton("No");
            context.runOnClient(mc -> check(KittenAddonsClient.config.readyColor == 0x123ABC, "Cancelling reset changed settings"));
            context.clickScreenButton("Reset");
            context.clickScreenButton("Yes");
            context.runOnClient(mc -> check(KittenAddonsClient.config.readyColor == new OverlayConfig().readyColor
                    && KittenAddonsClient.config.opacity == new OverlayConfig().opacity, "Confirmed reset did not restore settings"));
            context.clickScreenButton("Done");
            context.waitForScreen(null);
            testMenuAutoClose(context);
            testRngIntegration(context);
            testRagnarockOutsideDungeons(context);
            testHudCommands(context);
            testCatEars(context, world);
            testBloodRushIntegration(context, world);
        }
    }

    private static void testRagnarockOutsideDungeons(ClientGameTestContext context) {
        var completion = Component.literal("§a250/250❤   §lCASTING   §b600/600 (Ragnarock overlay fixture)");
        var overlayRewritten = new java.util.concurrent.atomic.AtomicBoolean();
        ClientReceiveMessageEvents.MODIFY_GAME.register((message, overlay) -> {
            if (!overlay || !message.equals(completion)) return message;
            overlayRewritten.set(true);
            return Component.literal("250/250❤   600/600");
        });
        context.runOnClient(mc -> {
            var connection = mc.getConnection();
            var config = KittenAddonsClient.config;
            var previousSettings = config.ragnarock;
            var inventory = mc.player.getInventory();
            int slot = inventory.getSelectedSlot();
            var previousItem = inventory.getItem(slot);
            var board = mc.level.getScoreboard();
            var sidebar = net.minecraft.world.scores.DisplaySlot.SIDEBAR;
            var previousObjective = board.getDisplayObjective(sidebar);
            var hub = board.addObjective("rag_hub", net.minecraft.world.scores.criteria.ObjectiveCriteria.DUMMY,
                    Component.literal("SKYBLOCK"), net.minecraft.world.scores.criteria.ObjectiveCriteria.RenderType.INTEGER, false, null);
            board.getOrCreatePlayerScore(net.minecraft.world.scores.ScoreHolder.forNameOnly("Area: Hub"), hub).set(1);
            board.setDisplayObjective(sidebar, hub);
            try {
                var serverData = net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl.class.getDeclaredField("serverData");
                serverData.setAccessible(true);
                Object previousServer = serverData.get(connection);
                serverData.set(connection, new net.minecraft.client.multiplayer.ServerData("Hub test", "mc.hypixel.net",
                        net.minecraft.client.multiplayer.ServerData.Type.OTHER));
                try {
                    RagnarockTracker.clear();
                    config.ragnarock = new RagnarockSettings();
                    config.ragnarock.partyChat = false;
                    config.ragnarock.hud = true;
                    ItemStack sword = new ItemStack(Items.GOLDEN_SWORD);
                    var tag = new CompoundTag();
                    tag.putString("id", "RAGNAROCK_AXE");
                    sword.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
                    sword.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Strength: +250"))));
                    inventory.setItem(slot, sword);

                    RagnarockTracker.use(mc);
                    connection.setActionBarText(new net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket(
                            Component.literal("§a250/250❤   §lCASTING IN 3s")));
                    connection.setActionBarText(new net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket(
                            Component.literal("§a250/250❤   §b600/600")));
                    inventory.setItem(slot, new ItemStack(Items.IRON_SWORD));
                    connection.handleSystemChat(new ClientboundSystemChatPacket(completion, true));
                    RagnarockTracker.tick(mc);
                    check(overlayRewritten.get(), "Ragnarock test did not rewrite the displayed overlay");
                    check(RagnarockTracker.hudText() != null && RagnarockTracker.hudText().startsWith("Rag: +375"),
                            "Ragnarock did not start its buff timer in the Hub");
                    check(chatContains(mc, "Strength gained: 375"), "Ragnarock did not report Strength in the Hub");
                    RagnarockWindowTracker.tick(mc, net.minecraft.util.Util.getMillis() + 10_000);
                    check(chatContains(mc, "Rag window: no damage recorded"), "Ragnarock did not report the window in the Hub");
                } finally {
                    RagnarockTracker.clear();
                    serverData.set(connection, previousServer);
                }
            } catch (ReflectiveOperationException ex) {
                throw new AssertionError("Ragnarock Hub test failed", ex);
            } finally {
                config.ragnarock = previousSettings;
                inventory.setItem(slot, previousItem);
                board.setDisplayObjective(sidebar, previousObjective);
                board.removeObjective(hub);
            }
        });
    }

    private static boolean chatContains(Minecraft mc, String text) throws ReflectiveOperationException {
        var chat = mc.gui.hud.getChat();
        var field = chat.getClass().getDeclaredField("allMessages");
        field.setAccessible(true);
        return ((List<?>) field.get(chat)).stream()
                .anyMatch(message -> message instanceof net.minecraft.client.multiplayer.chat.GuiMessage line
                        && line.content().getString().contains(text));
    }

    private static void testMenuAutoClose(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            var connection = mc.getConnection();
            var config = KittenAddonsClient.config;
            var previousMenu = mc.player.containerMenu;
            boolean oldLoadout = config.autoCloseLoadout, oldWardrobe = config.autoCloseWardrobe;
            boolean oldVisual = config.visualQolModuleEnabled;
            try {
                var field = net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl.class.getDeclaredField("serverData");
                field.setAccessible(true);
                Object oldServer = field.get(connection);
                field.set(connection, new net.minecraft.client.multiplayer.ServerData("Menu test", "mc.hypixel.net",
                        net.minecraft.client.multiplayer.ServerData.Type.OTHER));
                try {
                    config.visualQolModuleEnabled = config.autoCloseLoadout = config.autoCloseWardrobe = true;
                    var loadouts = new SimpleContainer(54);
                    var menu = ChestMenu.sixRows(99, mc.player.getInventory(), loadouts);
                    for (String power : List.of("SIGHTED", "SILKY", "FORT", "BIZARRE")) {
                        loadouts.setItem(15, rngItem("Loadout 2", "Left-click to equip!", "Right-click to edit!"));
                        var screen = openMenuTestScreen(mc, menu, "(1/3) Loadouts");
                        screen.clickSlot(15);
                        connection.handleSystemChat(new ClientboundSystemChatPacket(Component.literal("You equipped " + power + "!"), false));
                        MenuAutoCloseTracker.tick(mc);
                        check(mc.gui.screen() == null, "Named power confirmation did not close for " + power);
                    }
                    loadouts.setItem(15, rngItem("Loadout 2", "Left-click to equip!", "Right-click to edit!"));
                    var screen = openMenuTestScreen(mc, menu, "(1/3) Loadouts");
                    screen.clickSlot(15);
                    connection.handleSystemChat(new ClientboundSystemChatPacket(Component.literal("You equipped Loadout 1!"), false));
                    MenuAutoCloseTracker.tick(mc);
                    check(mc.gui.screen() == screen, "Closed on a different loadout");
                    connection.handleSystemChat(new ClientboundSystemChatPacket(Component.literal("You equipped Loadout 2!"), false));
                    MenuAutoCloseTracker.tick(mc);
                    check(mc.gui.screen() == null, "Matching loadout chat did not close the menu");

                    var wardrobe = new SimpleContainer(54);
                    wardrobe.setItem(37, rngItem("Slot 2: Ready"));
                    wardrobe.setItem(38, rngItem("Slot 3: Ready"));
                    var armorMenu = ChestMenu.sixRows(98, mc.player.getInventory(), wardrobe);
                    var wardrobeScreen = openMenuTestScreen(mc, armorMenu, "(1/3) Armor Sets");
                    wardrobeScreen.clickSlot(37);
                    connection.handleContainerSetSlot(new ClientboundContainerSetSlotPacket(98, 1, 38, rngItem("Slot 3: Equipped")));
                    MenuAutoCloseTracker.tick(mc);
                    check(mc.gui.screen() == wardrobeScreen, "Closed on another wardrobe slot");
                    connection.handleContainerSetSlot(new ClientboundContainerSetSlotPacket(98, 2, 37, rngItem("Slot 2: Equipped")));
                    MenuAutoCloseTracker.tick(mc);
                    check(mc.gui.screen() == null, "Matching wardrobe slot update did not close");

                    wardrobeScreen = openMenuTestScreen(mc, armorMenu, "(1/3) Armor Sets");
                    connection.handleContainerSetSlot(new ClientboundContainerSetSlotPacket(98, 3, 37, rngItem("Slot 2: Equipped")));
                    MenuAutoCloseTracker.tick(mc);
                    check(mc.gui.screen() == wardrobeScreen, "Unsolicited update closed wardrobe");

                    var oldHelmet = mc.player.getItemBySlot(EquipmentSlot.HEAD).copy();
                    try {
                        connection.handleContainerSetSlot(new ClientboundContainerSetSlotPacket(98, 4, 37, rngItem("Slot 2: Ready")));
                        wardrobeScreen.clickSlot(37);
                        connection.handleContainerSetSlot(new ClientboundContainerSetSlotPacket(0, 1,
                                InventoryMenu.ARMOR_SLOT_START, new ItemStack(Items.DIAMOND_HELMET)));
                        MenuAutoCloseTracker.tick(mc);
                        check(mc.gui.screen() == null, "Silent wardrobe armor change did not close");
                    } finally {
                        mc.player.setItemSlot(EquipmentSlot.HEAD, oldHelmet);
                    }

                } finally { field.set(connection, oldServer); }
            } catch (ReflectiveOperationException ex) { throw new AssertionError(ex); }
            finally {
                MenuAutoCloseTracker.clear();
                config.autoCloseLoadout = oldLoadout;
                config.autoCloseWardrobe = oldWardrobe;
                config.visualQolModuleEnabled = oldVisual;
                mc.player.containerMenu = previousMenu;
                mc.gui.setScreen(null);
            }
        });
    }

    private static MenuTestScreen openMenuTestScreen(Minecraft mc, ChestMenu menu, String title) {
        var screen = new MenuTestScreen(menu, mc.player.getInventory(), title);
        menu.setCarried(ItemStack.EMPTY);
        mc.player.containerMenu = menu;
        mc.gui.setScreen(screen);
        return screen;
    }

    private static final class MenuTestScreen extends ContainerScreen {
        MenuTestScreen(ChestMenu menu, Inventory inventory, String title) {
            super(menu, inventory, Component.literal(title));
        }

        void clickSlot(int index) {
            var slot = getMenu().getSlot(index);
            var click = new MouseButtonEvent(leftPos + slot.x + 8, topPos + slot.y + 8, new MouseButtonInfo(0, 0));
            mouseClicked(click, false);
            mouseReleased(click);
        }
    }

    private static void testCatEars(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runCommand("tp @a 0.5 100 0.5 0 0");
        context.runOnClient(mc -> {
            KittenAddonsClient.config.catEars.colour = 0xFF00FF;
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        });
        context.waitTicks(5);
        check(magentaPixels(context.takeScreenshot("cat-ears-third-person")) > 10, "Cat ears missing in third person");
        context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
        context.waitTicks(3);
        check(magentaPixels(context.takeScreenshot("cat-ears-first-person")) == 0, "Cat ears visible in first person");
        context.runOnClient(mc -> mc.gui.setScreen(new InventoryScreen(mc.player)));
        context.waitTicks(3);
        check(magentaPixels(context.takeScreenshot("cat-ears-inventory")) > 10, "Cat ears missing from the inventory preview");
        context.runOnClient(mc -> KittenAddonsClient.config.catEars.enabled = false);
        context.waitTicks(3);
        check(magentaPixels(context.takeScreenshot("cat-ears-disabled")) == 0, "Disabled cat ears still visible");
        context.runOnClient(mc -> {
            mc.gui.setScreen(null);
            KittenAddonsClient.config.catEars = new CatEarsSettings();
        });
    }

    private static void testHudCommands(ClientGameTestContext context) {
        for (String alias : List.of("kittenaddons", "ka", "hypeoverlay")) {
            context.runOnClient(mc -> {
                mc.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen("", false));
                try {
                    var dispatcher = net.fabricmc.fabric.api.client.command.v2.ClientCommands.getActiveDispatcher();
                    dispatcher.execute(alias + " hud", (net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource)
                            mc.player.connection.getSuggestionsProvider());
                } catch (com.mojang.brigadier.exceptions.CommandSyntaxException ex) {
                    throw new AssertionError("HUD command failed for " + alias, ex);
                }
                check(mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen, "HUD editor opened before chat closed");
                mc.gui.setScreen(null);
            });
            context.waitTicks(2);
            context.runOnClient(mc -> check(mc.gui.screen() instanceof HitCounterEditor, "HUD editor did not open for " + alias));
            if (alias.equals("ka")) {
                context.runOnClient(mc -> mc.gui.screen().keyPressed(new KeyEvent(GLFW.GLFW_KEY_ESCAPE, 0, 0)));
            } else {
                context.clickScreenButton("Done");
            }
            context.runOnClient(mc -> check(mc.gui.screen() == null, "HUD editor did not return to game for " + alias));
        }
    }

    private static void testBloodRushIntegration(ClientGameTestContext context, TestSingleplayerContext world) {
        world.getServer().runCommand("fill -106 99 -106 -104 99 -104 minecraft:stone");
        world.getServer().runCommand("tp @a -104.5 100 -104.5");
        world.getConnection().waitForChunksRender();
        context.runOnClient(mc -> {
            try {
                var field = net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl.class.getDeclaredField("serverData");
                field.setAccessible(true);
                field.set(mc.getConnection(), new net.minecraft.client.multiplayer.ServerData("Blood Rush test", "mc.hypixel.net",
                        net.minecraft.client.multiplayer.ServerData.Type.OTHER));
            } catch (ReflectiveOperationException ex) {
                throw new AssertionError("Cannot set up Blood Rush test connection", ex);
            }
            BloodRushTracker.clear();
            KittenAddonsClient.config.rng.enabled = false;
            KittenAddonsClient.config.bloodRush.witherOffset = 0;
            RngMeterTracker.location("mini-blood", "SKYBLOCK", "dungeon", "");
            check(new BloodRushCounter.Display("Rooms left: 0", "0 wither · 0 blood").equals(BloodRushTracker.display()),
                    "Dungeon location without a floor should render a waiting HUD");
        });
        sendDungeonMessage(world, "[MVP++] TestPlayer entered The Catacombs, Floor VII!");
        context.waitFor(mc -> new BloodRushCounter.Display("Rooms left: 0", "0 wither · 0 blood")
                .equals(BloodRushTracker.display()), 100);

        context.runOnClient(mc -> {
            var id = new net.minecraft.world.level.saveddata.maps.MapId(9001);
            var map = net.minecraft.world.level.saveddata.maps.MapItemSavedData.createForClient((byte) 0, true, mc.level.dimension());
            for (int z = 5; z < 23; z++) {
                for (int x = 5; x < 23; x++) map.setColor(x, z, (byte) 30);
            }
            map.setColor(24, 14, (byte) 119);
            map.setColor(36, 14, (byte) 18);
            mc.level.overrideMapData(id, map);
            var item = new ItemStack(Items.FILLED_MAP);
            item.set(DataComponents.MAP_ID, id);
            mc.player.getInventory().setItem(8, item);
        });
        context.waitFor(mc -> new BloodRushCounter.Display("Rooms left: 1", "1 wither · 0 blood")
                .equals(BloodRushTracker.display()), 100);

        var firstDoor = new net.minecraft.core.BlockPos(-105, 69, -121);
        var secondDoor = new net.minecraft.core.BlockPos(-89, 69, -105);
        var thirdDoor = new net.minecraft.core.BlockPos(-105, 69, -89);
        var bloodDoor = new net.minecraft.core.BlockPos(-89, 69, -73);
        var unknownDoor = new net.minecraft.core.BlockPos(-121, 99, -105);
        var offHeight = new net.minecraft.core.BlockPos(-121, 69, -105);
        var coal = net.minecraft.world.level.block.Blocks.COAL_BLOCK;
        var blackConcrete = coal;
        var redTerracotta = net.minecraft.world.level.block.Blocks.DYED_TERRACOTTA.red();
        world.getServer().runOnServer(server -> {
            var level = server.overworld();
            setBloodRushDoor(level, firstDoor, true, coal);
            setBloodRushDoor(level, secondDoor, false, blackConcrete);
            setBloodRushDoor(level, thirdDoor, true, blackConcrete);
            setBloodRushDoor(level, bloodDoor, false, redTerracotta);
            setBloodRushDoor(level, unknownDoor, false, net.minecraft.world.level.block.Blocks.GOLD_BLOCK);
            level.setBlockAndUpdate(offHeight, coal.defaultBlockState());
        });
        context.waitFor(mc -> mc.level.getBlockState(firstDoor).is(coal) && mc.level.getBlockState(secondDoor).is(blackConcrete)
                && mc.level.getBlockState(bloodDoor).is(redTerracotta), 100);
        context.waitFor(mc -> bloodRushMain("Rooms left: 4"), 100);
        String canceled = "[MVP++] CanceledMessage opened a WITHER door!";
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> overlay || !message.getString().equals(canceled));
        sendDungeonMessage(world, canceled);
        context.waitFor(mc -> bloodRushMain("Rooms left: 3"), 100);
        world.getServer().runCommand("fill -105 69 -122 -105 72 -120 minecraft:air");
        context.waitFor(mc -> mc.level.getBlockState(firstDoor).isAir(), 100);
        context.waitTick();
        context.runOnClient(mc -> check(bloodRushMain("Rooms left: 3"), "Chat and matching air update counted twice"));
        world.getServer().runCommand("fill -90 69 -105 -88 72 -105 minecraft:air");
        context.waitFor(mc -> mc.level.getBlockState(secondDoor).isAir(), 100);
        context.waitTick();
        context.runOnClient(mc -> check(bloodRushMain("Rooms left: 3"), "A block update changed the chat countdown"));
        sendDungeonMessage(world, "RegularMessage opened a WITHER door!");
        context.waitFor(mc -> bloodRushMain("Rooms left: 2"), 100);
        sendDungeonMessage(world, "RegularMessage opened a WITHER door!");
        context.waitFor(mc -> bloodRushMain("Rooms left: 1"), 100);
        sendDungeonMessage(world, "UnexpectedDoor opened a WITHER door!");
        context.waitFor(mc -> new BloodRushCounter.Display("Rooms left: 1", "0 wither · 1 blood")
                .equals(BloodRushTracker.display()), 100);
        sendDungeonMessage(world, "The BLOOD DOOR has been opened!");
        context.waitFor(mc -> bloodRushMain("Rooms left: 0"), 100);
        context.waitFor(mc -> BloodRushTracker.display() == null, 150);
        world.getServer().runOnServer(server -> {
            setBloodRushDoor(server.overworld(), firstDoor, true, coal);
            setBloodRushDoor(server.overworld(), secondDoor, false, coal);
        });
        sendDungeonMessage(world, "[MVP++] TestPlayer entered The Catacombs, Floor VI!");
        context.waitFor(mc -> bloodRushMain("Rooms left: 4"), 100);
        context.runOnClient(mc -> {
            var id = new net.minecraft.world.level.saveddata.maps.MapId(9001);
            var map = mc.level.getMapData(id);
            java.util.Arrays.fill(map.colors, (byte) 0);
            paintBloodRushRoom(map, 2, 2, 30);
            paintBloodRushRoom(map, 3, 2, 63);
            paintBloodRushRoom(map, 3, 3, 63);
            paintBloodRushRoom(map, 3, 4, 18);
            paintBloodRushRoom(map, 2, 3, 63);
            map.setColor(68, 58, (byte) 119);
            map.setColor(80, 68, (byte) 119);
            map.setColor(80, 90, (byte) 18);
            map.setColor(68, 80, (byte) 119);
        });
        context.waitFor(mc -> new BloodRushCounter.Display("Rooms left: 3", "2 wither · 1 blood")
                .equals(BloodRushTracker.display()), 100);
        context.runOnClient(mc -> {
            RngMeterTracker.location("mini-hub", "SKYBLOCK", "hub", "");
            KittenAddonsClient.config.bloodRush.hideAfterBlood = false;
            check(BloodRushTracker.display() == null, "Blood Rush HUD still visible after leaving Catacombs");
            KittenAddonsClient.config.bloodRush.hideAfterBlood = true;
            KittenAddonsClient.config.rng.enabled = true;
            KittenAddonsClient.config.bloodRush.witherOffset = -1;
        });
    }

    private static void paintBloodRushRoom(net.minecraft.world.level.saveddata.maps.MapItemSavedData map,
                                          int column, int row, int color) {
        int startX = 5 + column * 22;
        int startZ = 5 + row * 22;
        for (int z = startZ; z < startZ + 18; z++) {
            for (int x = startX; x < startX + 18; x++) map.setColor(x, z, (byte) color);
        }
    }

    private static void setBloodRushDoor(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos,
                                         boolean east, net.minecraft.world.level.block.Block block) {
        for (int y = 0; y < 4; y++) {
            for (int lane = -2; lane <= 2; lane++) {
                var material = Math.abs(lane) == 2 ? net.minecraft.world.level.block.Blocks.STONE_BRICKS : block;
                level.setBlockAndUpdate(pos.offset(east ? 0 : lane, y, east ? lane : 0), material.defaultBlockState());
            }
        }
    }

    private static boolean bloodRushMain(String text) {
        var display = BloodRushTracker.display();
        return display != null && display.main().equals(text);
    }

    private static void sendDungeonMessage(TestSingleplayerContext world, String message) {
        var packet = new net.minecraft.network.protocol.game.ClientboundSystemChatPacket(Component.literal(message), false);
        world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().forEach(player -> player.connection.send(packet)));
    }

    private static void testRngIntegration(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            // The connection stays local. Only its client-side server metadata is replaced for the tracker.
            var connection = mc.getConnection();
            var board = mc.level.getScoreboard();
            var previousSidebar = board.getDisplayObjective(net.minecraft.world.scores.DisplaySlot.SIDEBAR);
            var objective = board.addObjective("rng_test", net.minecraft.world.scores.criteria.ObjectiveCriteria.DUMMY,
                    Component.literal("SKYBLOCK"), net.minecraft.world.scores.criteria.ObjectiveCriteria.RenderType.INTEGER, false, null);
            var team = board.addPlayerTeam("rng_test_line");
            var owner = "§b";
            String profile = "00000000-0000-0000-0000-000000000001";
            try {
                var field = net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl.class.getDeclaredField("serverData");
                field.setAccessible(true);
                Object original = field.get(connection);
                field.set(connection, new net.minecraft.client.multiplayer.ServerData("RNG test", "mc.hypixel.net",
                        net.minecraft.client.multiplayer.ServerData.Type.OTHER));
                try {
                    RngMeterTracker.clear();
                    RngMeterTracker.resetProfile(profile);
                    mc.gui.hud.getChat().addClientSystemMessage(Component.literal("Profile ID: " + profile));
                    check(RngMeterTracker.profileId().equals(profile), "Client-added profile message was missed");

                    showRngMenu(mc, "Catacombs RNG Meters", rngItem("Catacombs (F2) RNG Meter",
                            "Selected Drop", "Recombobulator 3000", "Progress: 8.1%", "   762/9.4k"));
                    var meter = RngMeterTracker.profile().meter("F2");
                    check(meter.selected() && meter.current == 762 && meter.required == 9400, "Real overview format was not tracked");
                    showRngMenu(mc, "Catacombs (F2) RNG Meter", rngItem("Recombobulator 3000",
                            "Dungeon Score: 762/9,450", "SELECTED"),
                            rngItem("Scarf's Studies", "Dungeon Score: 762/1,260"));
                    check(meter.item.equals("Recombobulator 3000") && meter.required == 9450, "Selected exact goal was overwritten");
                    mc.gui.setScreen(null);

                    team.setPlayerPrefix(Component.literal("Catacombs ("));
                    team.setPlayerSuffix(Component.literal("F2)"));
                    board.addPlayerToTeam(owner, team);
                    board.getOrCreatePlayerScore(net.minecraft.world.scores.ScoreHolder.forNameOnly(owner), objective).set(1);
                    board.setDisplayObjective(net.minecraft.world.scores.DisplaySlot.SIDEBAR, objective);
                    RngMeterTracker.tick(mc);
                    check("F2".equals(RngMeterTracker.displayedFloor()), "Split sidebar floor was missed");

                    var canceled = net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME_CANCELED.invoker();
                    var score = Component.literal("Score: 303 (S+)");
                    canceled.onReceiveGameMessageCanceled(Component.literal("The Catacombs - F2"), false);
                    canceled.onReceiveGameMessageCanceled(score, false);
                    mc.gui.hud.getChat().addClientSystemMessage(score);
                    net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.invoker().onReceiveGameMessage(score, false);
                    check(meter.current == 1065 && meter.scores.equals(List.of(303)), "Canceled or replayed score was missed or counted twice");
                    KittenAddonsClient.config.rng.enabled = false;
                    RngMeterTracker.disable();
                    canceled.onReceiveGameMessageCanceled(Component.literal("The Catacombs - F2"), false);
                    mc.gui.hud.getChat().addClientSystemMessage(Component.literal("Score: 290 (S)"));
                    RngMeterTracker.tick(mc);
                    check(meter.current == 1065 && meter.scores.equals(List.of(303)), "Disabled RNG tracker processed a score");
                    String otherProfile = "00000000-0000-0000-0000-000000000002";
                    mc.gui.hud.getChat().addClientSystemMessage(Component.literal("Profile ID: " + otherProfile));
                    check(RngMeterTracker.profileId().equals(otherProfile), "Profile context was stale while tracker was disabled");
                    KittenAddonsClient.config.rng.enabled = true;
                    RngMeterTracker.syncProfile();
                    check(RngMeterTracker.profile().floors.isEmpty(), "Re-enabling tracker selected another profile's data");
                    mc.gui.hud.getChat().addClientSystemMessage(Component.literal("Profile ID: " + profile));
                    RngMeterTracker.resetProfile(otherProfile);

                    board.setDisplayObjective(net.minecraft.world.scores.DisplaySlot.SIDEBAR, previousSidebar);
                    RngMeterTracker.location("mini-hub", "SKYBLOCK", "hub", "");
                    check(RngMeterTracker.displayedFloor() == null, "Non-dungeon location retained the floor");

                    RngMeterTracker.clear();
                    mc.gui.hud.getChat().addClientSystemMessage(Component.literal("Profile ID: " + profile));
                    mc.gui.hud.getChat().addClientSystemMessage(Component.literal("[VIP] whotayo entered MM The Catacombs, Floor IV!"));
                    check("M4".equals(RngMeterTracker.displayedFloor()), "Client-added dungeon entry was missed");
                    mc.gui.hud.getChat().addClientSystemMessage(Component.literal("Score: 280 (S)"));
                    var master = RngMeterTracker.profile().meter("M4");
                    check(master.current == 196 && master.scores.equals(List.of(196)), "Client-added S score was missed");
                    master.item = "Second Master Star";
                    String username = mc.player.getGameProfile().name();
                    var found = Component.literal("[VIP] " + username + " just found a Second Master Star!");
                    canceled.onReceiveGameMessageCanceled(found, false);
                    check(master.current == 0 && master.dropSeen, "Canceled drop announcement did not reset M4");
                    master.current = 25;
                    showRngMenu(mc, "Obsidian Chest", rngItem("Second Master Star ✪"));
                    check(master.current == 25, "Reward chest reset an already detected drop");
                    mc.gui.setScreen(null);
                    check(RngMeterTracker.resetFloor("m4") == 1 && master.current == 0
                            && master.item.equals("Second Master Star"), "Manual reset did not preserve the selection");
                    RngMeterTracker.location("mini-dungeon", "SKYBLOCK", "dungeon", "Catacombs (M7)");
                    check("M7".equals(RngMeterTracker.displayedFloor()), "API location floor was missed");
                    testOptionalLocationPacket();

                    var dispatcher = net.fabricmc.fabric.api.client.command.v2.ClientCommands.getActiveDispatcher();
                    var source = (net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource)
                            connection.getSuggestionsProvider();
                    for (String alias : List.of("kittenaddons", "ka", "hypeoverlay")) {
                        String command = alias + " rng item Second Master Star";
                        var parsed = dispatcher.parse(command, source);
                        check(!parsed.getReader().canRead() && parsed.getContext().getCommand() != null
                                        && parsed.getContext().build(command).getArgument("name", String.class).equals("Second Master Star"),
                                "RNG command rejected an item name containing spaces for " + alias);
                        var rng = dispatcher.getRoot().getChild(alias).getChild("rng");
                        rng.findAmbiguities((parent, child, sibling, inputs) -> {
                            throw new AssertionError("Ambiguous RNG subcommands for " + alias + ": " + inputs);
                        });
                    }
                } finally {
                    RngMeterTracker.resetProfile(profile);
                    RngMeterTracker.clear();
                    field.set(connection, original);
                }
            } catch (ReflectiveOperationException ex) {
                throw new AssertionError("RNG integration test failed", ex);
            } finally {
                board.setDisplayObjective(net.minecraft.world.scores.DisplaySlot.SIDEBAR, previousSidebar);
                board.removeObjective(objective);
                board.removePlayerTeam(team);
                mc.gui.setScreen(null);
            }
        });
    }

    private static void testOptionalLocationPacket() throws ReflectiveOperationException {
        Class<?> api;
        try {
            api = Class.forName("net.hypixel.modapi.HypixelModAPI");
        } catch (ClassNotFoundException ignored) {
            return;
        }
        Class<?> packet = Class.forName("net.hypixel.modapi.packet.impl.clientbound.event.ClientboundLocationPacket");
        Class<?> packetInterface = Class.forName("net.hypixel.modapi.packet.ClientboundHypixelPacket");
        Class<?> type = Class.forName("net.hypixel.data.type.ServerType");
        Object skyblock = ((java.util.Optional<?>) type.getMethod("valueOf", String.class).invoke(null, "SKYBLOCK")).orElseThrow();
        Object location = packet.getConstructor(String.class, type, String.class, String.class, String.class)
                .newInstance("mini-test", skyblock, null, "dungeon", "Catacombs (F3)");
        api.getMethod("handle", packetInterface).invoke(api.getMethod("getInstance").invoke(null), location);
        check("F3".equals(RngMeterTracker.displayedFloor()), "Installed Mod API location callback was missed");
    }

    private static ItemStack rngItem(String name, String... lore) {
        var item = new ItemStack(Items.PAPER);
        item.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        item.set(DataComponents.LORE, new ItemLore(java.util.Arrays.stream(lore).map(Component::literal).map(Component.class::cast).toList()));
        return item;
    }

    private static void showRngMenu(net.minecraft.client.Minecraft mc, String title, ItemStack... items) {
        var inventory = new net.minecraft.world.SimpleContainer(27);
        for (int i = 0; i < items.length; i++) inventory.setItem(i, items[i]);
        var menu = net.minecraft.world.inventory.ChestMenu.threeRows(99, mc.player.getInventory(), inventory);
        mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.ContainerScreen(menu, mc.player.getInventory(), Component.literal(title)));
        RngMeterTracker.tick(mc);
    }

    private static void search(ClientGameTestContext context, String query) {
        context.runOnClient(mc -> field(mc.gui.screen(), "Search").setValue(query));
        context.waitTicks(2);
    }

    private static EditBox field(Screen screen, String label) {
        return screen.children().stream().filter(EditBox.class::isInstance).map(EditBox.class::cast)
                .filter(box -> box.getMessage().getString().equals(label)).findFirst().orElseThrow();
    }

    private static void clickField(Screen screen, EditBox field) {
        var event = new MouseButtonEvent(field.getX() + 5, field.getY() + 10, new MouseButtonInfo(0, 0));
        check(screen.mouseClicked(event, false), "Number field did not accept focus");
        screen.mouseReleased(event);
    }

    private static void testHitGeometry() {
        Vec3 feet = Vec3.ZERO;
        check(HitPreview.withinRadius(feet, new AABB(6.3, 6.3, 6.3, 10, 10, 10), 6.3), "Inclusive cube corner missed");
        check(HitPreview.withinRadius(feet, new AABB(-12, -12, -12, -6.3, -6.3, -6.3), 6.3), "Negative edge missed");
        check(HitPreview.withinRadius(feet, new AABB(-10, -10, -10, 10, 10, 10), 6.3), "Containing hitbox missed");
        check(!HitPreview.withinRadius(feet, new AABB(0, 6.31, 0, 1, 7, 1), 6.3), "Vertical miss counted");
        check(!HitPreview.withinRadius(feet, new AABB(6.31, 0, 0, 7, 1, 1), 6.3), "X-axis miss counted");
        check(!HitPreview.withinRadius(feet, new AABB(0, 0, -7, 1, 1, -6.31), 6.3), "Z-axis miss counted");
        check(HitPreview.withinRadius(feet, new AABB(6.5, 0, 0, 7.5, 1, 1), 7), "Radius setting ignored");
    }

    private static void testItemDetection(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            check(!HyperionDetector.isHyperion(ItemStack.EMPTY), "Empty item was detected");
            var stack = new ItemStack(Items.IRON_SWORD);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal("Heroic Hyperion"));
            check(!HyperionDetector.isHyperion(stack), "Name alone was accepted");
            stack.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Ability: Wither Impact RIGHT CLICK"))));
            check(HyperionDetector.isHyperion(stack), "Name/lore fallback failed");
            var attributes = new CompoundTag();
            attributes.putString("id", "OTHER_ITEM");
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(attributes));
            check(!HyperionDetector.isHyperion(stack), "Wrong authoritative item id was accepted");
            attributes.putString("id", "HYPERION");
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(attributes));
            check(HyperionDetector.isHyperion(stack), "Root item id failed");
            var nested = new CompoundTag();
            nested.put("ExtraAttributes", attributes);
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(nested));
            check(HyperionDetector.isHyperion(stack), "Nested item id failed");
        });
    }

    // The test world has only gray stone and sky. The ring's bright cyan has a distinct RGB range.
    private static int cyanPixels(Path path) {
        try {
            var image = ImageIO.read(path.toFile());
            int count = 0;
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int rgb = image.getRGB(x, y);
                    int r = (rgb >>> 16) & 255, g = (rgb >>> 8) & 255, b = rgb & 255;
                    if (r < 130 && g > 160 && b > 180 && g - r > 60) count++;
                }
            }
            return count;
        } catch (IOException ex) {
            throw new AssertionError("Could not inspect test screenshot", ex);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static int magentaPixels(Path path) {
        try {
            var image = ImageIO.read(path.toFile());
            int count = 0;
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    int rgb = image.getRGB(x, y);
                    int r = (rgb >>> 16) & 255, g = (rgb >>> 8) & 255, b = rgb & 255;
                    if (r > 110 && g < 35 && b > 110) count++;
                }
            }
            return count;
        } catch (IOException ex) {
            throw new AssertionError("Could not inspect test screenshot", ex);
        }
    }
}

