package dev.kittenaddons;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ArrayList;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.scores.DisplaySlot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RngMeterTracker {
    private static final Logger LOGGER = LoggerFactory.getLogger("kittenaddons");
    private static final Path DATA_PATH = FabricLoader.getInstance().getConfigDir().resolve("kittenaddons/rng-meter.json");
    private static RngMeterData data = new RngMeterData();
    private static String trackingProfileId = "default";
    private static RngRunState run = new RngRunState();
    private static boolean printing;
    private static AbstractContainerScreen<?> lastMenu;
    private static final Map<Integer, ItemStack> menuItems = new HashMap<>();
    private static final Map<Integer, RngMeterParser.MenuValue> menuValues = new HashMap<>();
    private static RngSettings parserSettings;
    private static RngMeterParser parser;
    private static AbstractContainerScreen<?> rewardScreen;
    private static final Map<Integer, ItemStack> rewardItems = new HashMap<>();
    private static final RngClaim claim = new RngClaim();
    private static String croesusFloor;
    private static boolean croesus;
    private static long claimDebugUntil;
    private static long titleUntil;
    private static Component titleText, subtitleText;

    private RngMeterTracker() {}

    static void invalidatePatterns() { parserSettings = null; }

    static RngSettings settings() { return KittenAddonsClient.config.rng; }

    private static RngMeterParser parser() {
        if (parserSettings != settings()) {
            parserSettings = settings();
            parser = new RngMeterParser(parserSettings);
        }
        return parser;
    }

    static void load() {
        try { data = RngMeterData.load(DATA_PATH); }
        catch (IOException ex) { LOGGER.warn("[RngDebug] Cannot read RNG data; using defaults.", ex); }
    }

    private static void save() {
        try { data.save(DATA_PATH); }
        catch (IOException ex) { LOGGER.error("[RngDebug] Cannot save RNG data", ex); }
    }

    private static void debug(String message, Object... args) {
        if (settings().debug) LOGGER.info("[RngDebug] " + message, args);
    }

    static String profileId() { return SkyBlockProfile.current(); }
    static RngMeterData.Profile profile() { return data.profile(profileId()); }

    static void resetProfile(String id) {
        data.profiles.remove(id);
        if (profileId().equals(id)) clearMenu();
        save();
        debug("Reset RNG data for profile {}", id);
    }

    static void disable() {
        clearRun();
        clearMenu();
        rewardScreen = null;
        rewardItems.clear();
        croesusFloor = null;
        croesus = false;
        claimDebugUntil = 0;
        if (titleText != null && now() < titleUntil) Minecraft.getInstance().gui.hud.clearTitles();
        titleText = null;
        subtitleText = null;
        titleUntil = 0;
    }

    static void clear() {
        SkyBlockProfile.clear();
        trackingProfileId = "default";
        clearRun();
        clearMenu();
        rewardScreen = null;
        croesusFloor = null;
        croesus = false;
    }

    private static void clearRun() {
        run = new RngRunState();
    }

    private static void clearMenu() {
        lastMenu = null;
        menuItems.clear();
        menuValues.clear();
    }

    private static boolean onHypixel(Minecraft mc) {
        return mc.getCurrentServer() != null
                && ServerAddress.isHypixel(mc.getCurrentServer().ip);
    }

    static void tick(Minecraft mc) {
        if (!onHypixel(mc)) {
            BloodRushTracker.clear();
            clearRun();
            clearMenu();
            return;
        }
        if (!settings().enabled) {
            if (BloodRushTracker.enabled()) updateDungeon(mc);
            clearRun();
            clearMenu();
            return;
        }
        syncProfile();
        updateDungeon(mc);
        if (mc.player == null) {
            clearMenu();
            return;
        }
        scanMenu(mc);
        scanReward(mc);
    }

    private static void scanReward(Minecraft mc) {
        if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> screen)) {
            rewardScreen = null;
            rewardItems.clear();
            return;
        }
        String title = RngMeterParser.strip(screen.getTitle().getString());
        if (title.toLowerCase(Locale.ROOT).contains("croesus")) {
            croesus = true;
            String floor = parser().floor(title, title);
            if (floor != null) croesusFloor = floor;
        }
        if (parser().match("rewardChest", title) == null) {
            rewardScreen = null;
            rewardItems.clear();
            return;
        }
        if (rewardScreen != screen) {
            rewardScreen = screen;
            rewardItems.clear();
            debug("Reward chest title: raw=[{}] stripped=[{}]", screen.getTitle().getString(), title);
        }
        boolean contentsChanged = false;
        for (var slot : screen.getMenu().slots) {
            if (slot.container == mc.player.getInventory()) continue;
            ItemStack item = slot.getItem();
            if (rewardItems.containsKey(slot.index) && ItemStack.matches(rewardItems.get(slot.index), item)) continue;
            rewardItems.put(slot.index, item.copy());
            contentsChanged = true;
            debug("Reward slot {} item: {}", slot.index, item.isEmpty() ? "<empty>" : item.getHoverName().getString());
            if (!item.isEmpty()) for (var line : Screen.getTooltipFromItem(mc, item))
                debug("Reward slot {} tooltip: raw=[{}] stripped=[{}]", slot.index, line.getString(), RngMeterParser.strip(line.getString()));
        }
        var names = new ArrayList<String>();
        for (var entry : screen.getMenu().slots) {
            if (entry.container == mc.player.getInventory() || entry.getItem().isEmpty()) continue;
            var stack = entry.getItem();
            String name = RngMeterParser.strip(stack.getHoverName().getString());
            names.add(name);
            if (name.equalsIgnoreCase("Enchanted Book")) {
                for (var line : Screen.getTooltipFromItem(mc, stack)) {
                    String enchantment = RngMeterParser.strip(line.getString());
                    if (!enchantment.isBlank()) names.add(name + " (" + enchantment + ")");
                }
            }
        }
        String floor = parser().floor(title, title);
        if (floor == null) floor = croesus ? croesusFloor : run.floor();
        if (contentsChanged) debug("Reward chest candidates: floor={} dungeon={} croesus={} items={}", floor, run.floor(), croesusFloor, names);
        notifyDrop(claim.claim(profile(), floor, names), "chest");
    }

    private static void notifyDrop(List<String> matched, String source) {
        if (!matched.isEmpty()) {
            claimDebugUntil = now() + 5000;
            debug("Selected reward reset on floors {} via {}", matched, source);
            save();
            for (String matchedFloor : matched) {
                var meter = profile().meter(matchedFloor);
                print(settings().claimMessage, matchedFloor, meter, 0);
                showDropTitle(matchedFloor, meter.item, false);
            }
            DungeonDropStreakModule.drops(matched);
        }
    }

    public static void chestClick(AbstractContainerScreen<?> screen, net.minecraft.world.inventory.Slot slot, int slotId) {
        var mc = Minecraft.getInstance();
        if (!settings().enabled || !onHypixel(mc) || mc.player == null || slot == null) return;
        String title = RngMeterParser.strip(screen.getTitle().getString());
        if (title.toLowerCase(Locale.ROOT).contains("croesus")) {
            croesus = true;
            var tooltip = Screen.getTooltipFromItem(mc, slot.getItem());
            String text = String.join("\n", tooltip.stream().map(line -> RngMeterParser.strip(line.getString())).toList());
            croesusFloor = parser().floor(text, text);
            debug("Croesus slot {} clicked, parsed floor={}", slotId, croesusFloor);
            return;
        }
        if (parser().match("rewardChest", title) == null) return;
        scanReward(mc);
        var button = slot.getItem();
        var tooltip = Screen.getTooltipFromItem(mc, button);
        String text = String.join("\n", tooltip.stream().map(line -> RngMeterParser.strip(line.getString())).toList());
        debug("Reward chest slot {} clicked: [{}]", slotId, text);
    }

    private static long now() { return System.nanoTime() / 1_000_000; }

    private static void setFloor(String floor, String source, int elapsed) {
        if (!floor.equals(run.floor())) {
            croesus = false;
            croesusFloor = null;
        }
        if (run.observe(floor, elapsed, source.equals("chat"), now())) {
            var meter = profile().floors.get(floor);
            if (meter != null) meter.dropSeen = false;
            debug("Floor set: {} (source: {})", floor, source);
        }
        if (!floor.equals(profile().lastFloor)) {
            profile().lastFloor = floor;
            save();
        }
    }

    private static void updateDungeon(Minecraft mc) {
        BloodRushTracker.world(mc.level);
        if (settings().enabled) {
            String previousFloor = run.floor();
            run.world(mc.level, now());
            if (previousFloor != null && run.floor() == null) debug("Floor cleared: {} (source: world)", previousFloor);
        }
        if (mc.level == null) return;
        var board = mc.level.getScoreboard();
        var objective = board.getDisplayObjective(DisplaySlot.SIDEBAR);
        var playerTeam = mc.player == null ? null : board.getPlayersTeam(mc.player.getScoreboardName());
        if (playerTeam != null && playerTeam.getColor().isPresent()) {
            var teamObjective = board.getDisplayObjective(playerTeam.getColor().get().displaySlot());
            if (teamObjective != null) objective = teamObjective;
        }
        if (objective == null) return;
        String sidebarFloor = null;
        int observedElapsed = -1;
        for (var entry : board.listPlayerScores(objective)) {
            var team = board.getPlayersTeam(entry.owner());
            String prefix = team == null ? "" : team.getPlayerPrefix().getString();
            String suffix = team == null ? "" : team.getPlayerSuffix().getString();
            // Hypixel may split a sidebar line across a team prefix, score name and suffix.
            for (String line : List.of(prefix + entry.owner() + suffix,
                    prefix + entry.ownerName().getString() + suffix, entry.ownerName().getString())) {
                String text = RngMeterParser.strip(line);
                String floor = RngMeterParser.validFloor(parser().first("dungeonFloor", text));
                if (floor != null) sidebarFloor = floor;
                var timer = parser().match("elapsed", text);
                if (timer != null && timer.groupCount() >= 2) {
                    try {
                        int minutes = timer.group(1) == null ? 0 : Integer.parseInt(timer.group(1));
                        observedElapsed = minutes * 60 + Integer.parseInt(timer.group(2));
                    } catch (NumberFormatException ignored) {}
                }
            }
        }
        if (sidebarFloor != null) observeDungeon(mc, sidebarFloor, "sidebar", observedElapsed);
    }

    private static void observeDungeon(Minecraft mc, String floor, String source, int elapsed) {
        BloodRushTracker.observe(mc.level, floor, elapsed);
        if (settings().enabled && floor != null) setFloor(floor, source, elapsed);
    }

    static void location(String server, String type, String mode, String map) {
        var mc = Minecraft.getInstance();
        if ((!settings().enabled && !BloodRushTracker.enabled()) || !onHypixel(mc)) return;
        if (settings().enabled) {
            run.world(mc.level, now());
            debug("API location: server={} type={} mode={} map={}", server, type, mode, map);
        }
        String floor = parser().apiFloor(mode, map);
        boolean dungeon = parser().match("apiDungeonHub", mode) == null
                && (floor != null || parser().match("apiDungeon", mode) != null);
        if (dungeon) {
            observeDungeon(mc, floor, "api", -1);
        } else if (!mode.isBlank() || (!type.isBlank() && !type.equalsIgnoreCase("SKYBLOCK"))) {
            BloodRushTracker.clear();
            if (run.floor() != null) debug("Floor cleared: {} (source: api)", run.floor());
            run.leave(now());
        }
    }

    private static void scanMenu(Minecraft mc) {
        if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> screen)
                || parser().match("menuTitle", RngMeterParser.strip(screen.getTitle().getString())) == null) {
            clearMenu();
            return;
        }
        String title = RngMeterParser.strip(screen.getTitle().getString());
        if (screen != lastMenu) {
            clearMenu();
            lastMenu = screen;
            debug("RNG Meter container title: raw=[{}] stripped=[{}] component={}", screen.getTitle().getString(), title, screen.getTitle());
        }
        boolean slotsChanged = false;
        var slots = screen.getMenu().slots;
        for (int i = 0; i < slots.size(); i++) {
            var slot = slots.get(i);
            if (slot.container == mc.player.getInventory()) continue;
            ItemStack stack = slot.getItem();
            if (ItemStack.matches(menuItems.getOrDefault(i, ItemStack.EMPTY), stack)) continue;
            slotsChanged = true;
            menuItems.put(i, stack.copy());
            menuValues.remove(i);
            if (stack.isEmpty()) continue;
            List<Component> tooltip = Screen.getTooltipFromItem(mc, stack);
            var stripped = new StringBuilder();
            for (var line : tooltip) {
                String raw = line.getString(), clean = RngMeterParser.strip(raw);
                debug("Tooltip slot {}: raw=[{}] stripped=[{}] component={}", i, raw, clean, line);
                stripped.append(clean).append('\n');
            }
            var value = parser().menuValue(title, stripped.toString());
            debug("Tooltip slot {} parsed: {}", i, value);
            if (value != null) menuValues.put(i, value);
        }
        if (!slotsChanged) return;
        // Collect the whole menu first so unselected rewards cannot overwrite the selected item's goal.
        var byFloor = new HashMap<String, RngMeterParser.MenuValue>();
        for (var value : menuValues.values()) byFloor.merge(value.floor(), value, RngMeterParser.MenuValue::preferred);
        boolean changed = false;
        for (var value : byFloor.values()) {
            changed |= !profile().floors.containsKey(value.floor());
            changed |= profile().meter(value.floor()).update(value);
        }
        if (changed) save();
    }

    static void receive(Component message, boolean overlay) {
        if (!overlay) receive(message, "game");
    }

    static void receiveCanceled(Component message, boolean overlay) {
        if (!overlay) receive(message, "canceled");
    }

    public static void receiveDisplayed(Component message) {
        var mc = Minecraft.getInstance();
        if (printing || LocalNotifications.emitting()) return;
        if (mc.isSameThread()) receive(message, "chat");
        else mc.execute(() -> receive(message, "chat"));
    }

    static void syncProfile() {
        String id = profileId();
        if (trackingProfileId.equals(id)) return;
        if (!trackingProfileId.equals("default")) clearRun();
        trackingProfileId = id;
        clearMenu();
        debug("Profile ID parsed: {}", id);
        if (run.floor() != null) setFloor(run.floor(), "chat", -1);
    }

    private static void receive(Component message, String source) {
        var mc = Minecraft.getInstance();
        if (printing || !onHypixel(mc)) return;
        String raw = message.getString();
        String text = RngMeterParser.strip(raw);
        // Profile identity is connection context. Keep it current even when the tracker is off.
        SkyBlockProfile.receive(text, parser());
        if (!settings().enabled && !BloodRushTracker.enabled()) return;
        if (settings().enabled) {
            if (now() < claimDebugUntil) LOGGER.info("[RngDebug] Post-claim chat ({}): raw=[{}] stripped=[{}]", source, raw, text);
            syncProfile();
        }
        updateDungeon(mc);
        String entered = parser().enteredFloor(text);
        if (entered != null) observeDungeon(mc, entered, "chat", -1);
        if (!settings().enabled) return;
        String summary = RngMeterParser.validFloor(parser().first("summaryFloor", text));
        if (summary != null) {
            run.summary(summary, now());
            debug("Run summary floor: {} (source: {})", summary, source);
        }
        debug("Chat (source={}, dungeon floor={}): raw=[{}] stripped=[{}] component={}", source, run.floor(), raw, text, message);
        if (mc.player != null) notifyDrop(claim.fromChat(profile(), run.floor(), mc.player.getGameProfile().name(), text, parser()), source);
        var score = parser().runScore(text);
        if (score == null) return;
        String floor = run.scoreFloor(now());
        if (floor == null) {
            debug("Score parsed: {} ({}) (ignored: duplicate or unknown floor)", score.score(), score.rank());
            return;
        }
        DungeonSessionStatsModule.record(floor, score);
        var meter = profile().meter(floor);
        long progress = meter.current;
        meter.record(score.gained());
        if (meter.dropSeen) meter.current = progress;
        profile().lastFloor = floor;
        save();
        debug("Run parsed: profile={} floor={} score={} rank={} gained={} item={} progress={}/{} runs={}",
                profileId(), floor, score.score(), score.rank(), score.gained(), meter.itemName(), meter.current, meter.required, meter.runs(settings().defaultScore));
        if (settings().chat) print(meter.full() ? settings().fullMessage : settings().normalMessage, floor, meter, score.gained());
        if (meter.full() && settings().fullSound) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1));
        DungeonDropStreakModule.record(floor, meter);
    }

    static String displayedFloor() {
        return run.floor() != null ? run.floor() : settings().dungeonOnly ? null : profile().lastFloor;
    }

    static int resetFloor(String input) {
        String floor = RngMeterParser.validFloor(input);
        if (floor == null) {
            LocalNotifications.show(NotificationSettings.Notice.RNG_INVALID, "Use F1–F7 or M1–M7.");
            return 0;
        }
        profile().meter(floor).current = 0;
        save();
        LocalNotifications.show(NotificationSettings.Notice.RNG_RESET, floor + " meter reset to 0.");
        return 1;
    }

    static int printAll(String filter) {
        boolean found = false;
        for (String prefix : List.of("F", "M")) {
            for (int i = 1; i <= 7; i++) {
                String floor = prefix + i;
                var meter = profile().floors.get(floor);
                if (meter != null && meter.selected() && meter.item.toLowerCase(Locale.ROOT).contains(filter.toLowerCase(Locale.ROOT))) {
                    print(settings().normalMessage, floor, meter, 0);
                    found = true;
                }
            }
        }
        if (!found && !filter.isBlank()) LocalNotifications.show(NotificationSettings.Notice.RNG_NOT_FOUND, "No tracked RNG meter for " + filter);
        return 1;
    }

    static void preview(String template, boolean full) {
        var meter = new RngMeterData.Meter();
        meter.item = "Giant's Sword";
        meter.current = full ? 62500 : 45200;
        meter.required = 62500;
        meter.scores.add(300);
        print(template, "M4", meter, 300);
    }

    static void previewDropTitle() {
        if (!settings().enabled) return;
        String floor = run.floor() != null ? run.floor() : profile().lastFloor;
        var meter = floor == null ? null : profile().floors.get(floor);
        if (meter == null || !meter.selected()) {
            LocalNotifications.show(NotificationSettings.Notice.RNG_NO_DROP, "No selected drop for the current floor.");
            return;
        }
        showDropTitle(floor, meter.item, true);
    }

    private static void showDropTitle(String floor, String item, boolean preview) {
        var mc = Minecraft.getInstance();
        if (settings().dropTitle || preview) {
            titleText = formatted(RngClaim.titleText(settings().dropTitleText, item, floor));
            subtitleText = formatted(RngClaim.titleText(settings().dropSubtitleText, item, floor));
            titleUntil = now() + settings().dropTitleSeconds * 1000L;
            mc.gui.hud.setTimes(0, settings().dropTitleSeconds * 20, 0);
            mc.gui.hud.setSubtitle(subtitleText);
            mc.gui.hud.setTitle(titleText);
        }
        if (settings().dropSound) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_LEVELUP, 1));
    }

    public static void drawDropTitle(net.minecraft.client.gui.GuiGraphicsExtractor graphics) {
        if (!settings().enabled || titleText == null || now() >= titleUntil) return;
        var font = Minecraft.getInstance().font;
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(graphics.guiWidth() / 2f, graphics.guiHeight() / 2f - 40);
            pose.scale(3, 3);
            graphics.centeredText(font, titleText, 0, 0, 0xFFFFFFFF);
            pose.scale(0.5f, 0.5f);
            graphics.centeredText(font, subtitleText, 0, 24, 0xFFFFFFFF);
        } finally { pose.popMatrix(); }
    }

    private static void print(String template, String floor, RngMeterData.Meter meter, int gained) {
        var mc = Minecraft.getInstance();
        if (mc.player != null && !template.isEmpty()) {
            printing = true;
            try {
                LocalNotifications.showBody(RngMeterData.message(template, floor, meter, gained, settings().defaultScore));
            } finally { printing = false; }
        }
    }

    static Component formatted(String text) {
        return formatted(text, Style.EMPTY);
    }

    static Component formatted(String text, Style initial) {
        var result = Component.empty();
        var segment = new StringBuilder();
        Style style = initial;
        for (int i = 0; i < text.length(); i++) {
            char character = text.charAt(i);
            if (character == '&' && i + 1 < text.length()) {
                var format = ChatFormatting.getByCode(text.charAt(i + 1));
                if (format != null) {
                    result.append(Component.literal(segment.toString()).withStyle(style));
                    segment.setLength(0);
                    style = style.applyLegacyFormat(format);
                    i++;
                    continue;
                }
            }
            segment.append(character);
        }
        return result.append(Component.literal(segment.toString()).withStyle(style));
    }
}
