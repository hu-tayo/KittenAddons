package dev.kittenaddons;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.scores.DisplaySlot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class BloodRushTracker {
    private static final Logger LOGGER = LoggerFactory.getLogger("kittenaddons");
    private static final Pattern FLOOR = Pattern.compile("(?i)\\bCatacombs\\s*\\((E|F[0-7]|M[1-7])\\)");
    // Room-center origin and doorway probe shared by FunnyMap and dtMap.
    private static final int ORIGIN = -185;
    private static final int CELL_SIZE = 32;
    private static final int DOOR_Y = 69;
    private static final long SCAN_INTERVAL_MS = 1000;
    private static Run run;
    private static boolean inCatacombs;

    private BloodRushTracker() {}

    static void clear() {
        run = null;
        inCatacombs = false;
    }

    static void tick(Minecraft mc) {
        long now = now();
        if (!updateContext(mc, now)) return;
        if (!run.stable && now - run.lastScan >= SCAN_INTERVAL_MS) run.scan(now);
        run.checkOpenDoors(now);
    }

    static void receive(Component message, boolean overlay) {
        if (overlay || !KittenAddonsClient.config.bloodRush.enabled) return;
        var type = BloodRushCounter.parse(message.getString());
        if (type == null) return;
        long now = now();
        var mc = Minecraft.getInstance();
        if (updateContext(mc, now) && run.counter.receive(type, now)) run.logTotals("chat " + type);
    }

    static BloodRushCounter.Display display() {
        var settings = KittenAddonsClient.config.bloodRush;
        if (!settings.enabled || !inCatacombs || (settings.hideAfterBlood && run.counter.hidden(now()))) return null;
        return BloodRushCounter.display(settings, run.counter.counts(run.cells.cardinality()));
    }

    private static long now() { return System.nanoTime() / 1_000_000; }

    private static boolean updateContext(Minecraft mc, long now) {
        var server = mc.getCurrentServer();
        if (!KittenAddonsClient.config.bloodRush.enabled || mc.level == null || mc.player == null
                || server == null || !ServerAddress.isHypixel(server.ip)) {
            clear();
            return false;
        }
        if (run != null && run.level != mc.level) clear();
        String floor = sidebarFloor(mc);
        if (floor == null) {
            inCatacombs = false;
            // Sidebar objectives can briefly disappear during a server update.
            if (run != null && now - run.lastSidebar >= 2000) clear();
            return false;
        }
        if (run == null || !run.floor.equals(floor)) run = new Run(mc.level, floor, now);
        run.lastSidebar = now;
        inCatacombs = true;
        return true;
    }

    private static String sidebarFloor(Minecraft mc) {
        var board = mc.level.getScoreboard();
        var objective = board.getDisplayObjective(DisplaySlot.SIDEBAR);
        var playerTeam = board.getPlayersTeam(mc.player.getScoreboardName());
        if (playerTeam != null && playerTeam.getColor().isPresent()) {
            var teamObjective = board.getDisplayObjective(playerTeam.getColor().get().displaySlot());
            if (teamObjective != null) objective = teamObjective;
        }
        if (objective == null) return null;
        for (var entry : board.listPlayerScores(objective)) {
            var team = board.getPlayersTeam(entry.owner());
            String prefix = team == null ? "" : team.getPlayerPrefix().getString();
            String suffix = team == null ? "" : team.getPlayerSuffix().getString();
            for (String text : List.of(prefix + entry.ownerName().getString() + suffix,
                    prefix + entry.owner() + suffix, entry.ownerName().getString())) {
                var match = FLOOR.matcher(RngMeterParser.strip(text));
                if (match.find()) return match.group(1).toUpperCase(Locale.ROOT);
            }
        }
        return null;
    }

    private static final class Run {
        final ClientLevel level;
        final String floor;
        final BloodRushCounter counter = new BloodRushCounter();
        final BitSet cells = new BitSet(BloodRushCounter.CELLS);
        final Set<BlockPos> sampledGaps = new HashSet<>();
        final Map<BlockPos, List<BlockPos>> closedColumns = new HashMap<>();
        long lastScan;
        long lastSidebar;
        int witherFound;
        int bloodFound;
        boolean stable;

        Run(ClientLevel level, String floor, long now) {
            this.level = level;
            this.floor = floor;
            lastScan = now - SCAN_INTERVAL_MS;
            LOGGER.info("[BloodRushDebug] {} scan starting, first room center x={} z={}, spacing={}, door probe y={}",
                    floor, ORIGIN, ORIGIN, CELL_SIZE, DOOR_Y);
        }

        void scan(long now) {
            lastScan = now;
            int previousCells = cells.cardinality();
            int previousDoors = witherFound + bloodFound;
            int grid = BloodRushCounter.GRID_SIZE;
            for (int row = 0; row < grid; row++) {
                for (int column = 0; column < grid; column++) {
                    int x = ORIGIN + column * CELL_SIZE;
                    int z = ORIGIN + row * CELL_SIZE;
                    boolean east = column + 1 == grid || sampleDoor(new BlockPos(x + CELL_SIZE / 2, DOOR_Y, z));
                    boolean south = row + 1 == grid || sampleDoor(new BlockPos(x, DOOR_Y, z + CELL_SIZE / 2));
                    if (east && south && loaded(new BlockPos(x, DOOR_Y, z))) cells.set(row * grid + column);
                }
            }
            stable = cells.cardinality() == BloodRushCounter.CELLS && previousCells == cells.cardinality()
                    && previousDoors == witherFound + bloodFound;
            if (stable || previousCells != cells.cardinality() || previousDoors != witherFound + bloodFound) {
                logTotals(stable ? "scan stable" : "scan progress");
            }
        }

        private boolean sampleDoor(BlockPos center) {
            if (!loaded(center)) return sampledGaps.contains(center);
            sampledGaps.add(center);
            Block block = level.getBlockState(center).getBlock();
            BloodRushCounter.DoorType type;
            if (block == Blocks.COAL_BLOCK) type = BloodRushCounter.DoorType.WITHER;
            else if (block == Blocks.DYED_TERRACOTTA.red()) type = BloodRushCounter.DoorType.BLOOD;
            else return true;
            if (!counter.discover(center.asLong(), type)) return true;
            if (type == BloodRushCounter.DoorType.WITHER) witherFound++;
            else bloodFound++;
            var blocks = new ArrayList<BlockPos>();
            blocks.add(center);
            for (int step : new int[]{-1, 1}) {
                for (int offset = step; Math.abs(offset) <= 4; offset += step) {
                    BlockPos pos = center.above(offset);
                    if (!level.getBlockState(pos).is(block)) break;
                    blocks.add(pos);
                }
            }
            closedColumns.put(center, blocks);
            LOGGER.info("[BloodRushDebug] {} door at {} block={} column={}", type, center.toShortString(),
                    BuiltInRegistries.BLOCK.getKey(block), blocks);
            return true;
        }

        void checkOpenDoors(long now) {
            var iterator = closedColumns.entrySet().iterator();
            while (iterator.hasNext()) {
                var door = iterator.next();
                if (!loaded(door.getKey()) || !door.getValue().stream().allMatch(pos -> level.getBlockState(pos).isAir())) continue;
                counter.opened(door.getKey().asLong(), now);
                iterator.remove();
                logTotals("air at " + door.getKey().toShortString());
            }
        }

        private boolean loaded(BlockPos pos) { return level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4); }

        void logTotals(String source) {
            var counts = counter.counts(cells.cardinality());
            LOGGER.info("[BloodRushDebug] {}: scanned {}/{}, detected {} wither and {} blood, remaining {} wither + {} blood = {}",
                    source, cells.cardinality(), BloodRushCounter.CELLS, witherFound, bloodFound,
                    counts.wither(), counts.blood(), counts.incomplete() ? "?" : counts.left());
        }
    }
}
