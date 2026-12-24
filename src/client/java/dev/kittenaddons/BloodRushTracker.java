package dev.kittenaddons;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class BloodRushTracker {
    private static final Logger LOGGER = LoggerFactory.getLogger("kittenaddons");
    private static final int GRID_ORIGIN = -185;
    private static final int CELL_SIZE = 32;
    private static final int MIN_DOOR_Y = 60;
    private static final int MAX_DOOR_Y = 110;
    private static final int[][] GAP_OFFSETS = {
            {0, 0}, {-1, 0}, {1, 0}, {0, -1}, {0, 1},
            {-1, -1}, {-1, 1}, {1, -1}, {1, 1}
    };
    private static final long SCAN_INTERVAL_MS = 1000;
    private static final long HUD_LOG_INTERVAL_MS = 5000;
    private static Run run;

    private BloodRushTracker() {}

    static void initialize() { LOGGER.info("[BloodRushDebug] Module initialised"); }

    static boolean enabled() { return KittenAddonsClient.config.bloodRush.enabled; }

    static void clear() { run = null; }

    static void world(ClientLevel level) {
        if (run == null || run.level == level) return;
        if (run.level == null) run.level = level;
        else clear();
    }

    // The RNG tracker forwards the same sidebar, entry chat and Mod API observations here.
    static void observe(ClientLevel level, String floor, int elapsed) {
        if (!enabled()) return;
        world(level);
        if (run == null || (floor != null && run.floor != null && !floor.equals(run.floor))
                || (elapsed >= 0 && run.elapsed >= 0 && elapsed + 10 < run.elapsed)) {
            run = new Run(level, now());
        }
        if (floor != null && run.floor == null) {
            run.floor = floor;
            LOGGER.info("[BloodRushDebug] Run started, floor: {}", floor);
            LOGGER.info("[BloodRushDebug] Scan starting: grid anchor x={} z={}, spacing={}, gap offsets ±1, door probe y={}–{}",
                    GRID_ORIGIN, GRID_ORIGIN, CELL_SIZE, MIN_DOOR_Y, MAX_DOOR_Y);
        }
        if (elapsed >= 0) run.elapsed = elapsed;
    }

    static void tick(Minecraft mc) {
        if (!enabled() || run == null || run.level == null || mc.player == null || run.floor == null) return;
        long now = now();
        if (run.doorY == null && now - run.lastScan >= SCAN_INTERVAL_MS) run.scan(now);
        run.checkOpenDoors();
    }

    static void receive(Component message, boolean overlay) {
        if (overlay || !enabled() || run == null) return;
        var type = BloodRushCounter.parse(message.getString());
        if (run.counter.receive(type, now())) run.logTotals("chat " + type);
    }

    static BloodRushCounter.Display display() {
        if (!enabled() || run == null) return null;
        var settings = KittenAddonsClient.config.bloodRush;
        if (settings.hideAfterBlood && run.counter.hidden(now())) return null;
        var counts = run.counter.counts(run.cells.cardinality());
        String status = run.status();
        if (counts.blood() != 0 && status != null) return BloodRushCounter.unknown(status);
        return BloodRushCounter.display(settings, counts);
    }

    static void logRender(BloodRushCounter.Display display) {
        if (!enabled() || run == null) return;
        long now = now();
        if (now - run.lastHudLog < HUD_LOG_INTERVAL_MS) return;
        run.lastHudLog = now;
        String state = display == null ? "hidden after blood opened" : display.main()
                + (display.detail() == null ? "" : " | " + display.detail());
        LOGGER.info("[BloodRushDebug] HUD render: {}", state);
    }

    private static long now() { return System.nanoTime() / 1_000_000; }

    private record Door(BlockPos pos, BloodRushCounter.DoorType type) {
        Block block() { return type == BloodRushCounter.DoorType.WITHER ? Blocks.COAL_BLOCK : Blocks.DYED_TERRACOTTA.red(); }
    }

    private static final class Run {
        ClientLevel level;
        String floor;
        int elapsed = -1;
        final BloodRushCounter counter = new BloodRushCounter();
        final BitSet cells = new BitSet(BloodRushCounter.CELLS);
        // Each X/Z gap contributes at most one door to each potential Y, even for wide doors.
        final Map<BlockPos, Map<Integer, Door>> gaps = new HashMap<>();
        final Map<Integer, Integer> heights = new TreeMap<>();
        final Map<BlockPos, List<BlockPos>> closedColumns = new HashMap<>();
        long lastScan;
        long lastHudLog;
        boolean attemptedScan;
        Integer doorY;
        int witherFound;
        int bloodFound;

        Run(ClientLevel level, long now) {
            this.level = level;
            lastScan = now - SCAN_INTERVAL_MS;
            lastHudLog = now - HUD_LOG_INTERVAL_MS;
        }

        String status() {
            if (!attemptedScan) return "waiting for dungeon";
            if (doorY != null) return null;
            int scanned = cells.cardinality();
            if (scanned == BloodRushCounter.CELLS && heights.isEmpty()) return "no doors found";
            return "scanning " + scanned + "/" + BloodRushCounter.CELLS;
        }

        void scan(long now) {
            lastScan = now;
            int previousCells = cells.cardinality();
            var previousHeights = new TreeMap<>(heights);
            int grid = BloodRushCounter.GRID_SIZE;
            for (int row = 0; row < grid; row++) {
                for (int column = 0; column < grid; column++) {
                    int x = GRID_ORIGIN + column * CELL_SIZE;
                    int z = GRID_ORIGIN + row * CELL_SIZE;
                    boolean east = column + 1 == grid || sampleGap(new BlockPos(x + CELL_SIZE / 2, 0, z));
                    boolean south = row + 1 == grid || sampleGap(new BlockPos(x, 0, z + CELL_SIZE / 2));
                    if (east && south && loaded(new BlockPos(x, 0, z))) cells.set(row * grid + column);
                }
            }
            boolean heightsChanged = !previousHeights.equals(heights);
            if (!attemptedScan || heightsChanged) LOGGER.info("[BloodRushDebug] Observed door heights (Y=gap count): {}", heights);
            boolean complete = cells.cardinality() == BloodRushCounter.CELLS && previousCells == cells.cardinality();
            if (complete && !heightsChanged && !heights.isEmpty()) {
                selectDoorHeight();
                logTotals("scan stable");
            } else if (!attemptedScan || heightsChanged || previousCells != cells.cardinality()) {
                logTotals("scan progress");
            }
            attemptedScan = true;
        }

        private boolean sampleGap(BlockPos gap) {
            var chunk = level.getChunkSource().getChunkNow(gap.getX() >> 4, gap.getZ() >> 4);
            if (chunk == null) return gaps.containsKey(gap);
            boolean firstSample = !gaps.containsKey(gap);
            var candidates = gaps.computeIfAbsent(gap, ignored -> new HashMap<>());
            var probe = new BlockPos.MutableBlockPos();
            for (int y = MIN_DOOR_Y; y <= MAX_DOOR_Y; y++) {
                if (candidates.containsKey(y)) continue;
                for (int[] offset : GAP_OFFSETS) {
                    probe.set(gap.getX() + offset[0], y, gap.getZ() + offset[1]);
                    Block block = chunk.getBlockState(probe).getBlock();
                    BloodRushCounter.DoorType type;
                    if (block == Blocks.COAL_BLOCK) type = BloodRushCounter.DoorType.WITHER;
                    else if (block == Blocks.DYED_TERRACOTTA.red()) type = BloodRushCounter.DoorType.BLOOD;
                    else continue;
                    candidates.put(y, new Door(probe.immutable(), type));
                    heights.merge(y, 1, Integer::sum);
                    LOGGER.info("[BloodRushDebug] Door height candidate: {} at {} block={}",
                            type, probe.toShortString(), BuiltInRegistries.BLOCK.getKey(block));
                    break;
                }
            }
            if (firstSample && candidates.isEmpty()) {
                LOGGER.info("[BloodRushDebug] Door probe miss at x={}, z={}: y=69 {}, y=99 {}", gap.getX(), gap.getZ(),
                        blockKey(gap.atY(69)), blockKey(gap.atY(99)));
            }
            return true;
        }

        private void selectDoorHeight() {
            int mostGaps = 0;
            for (var height : heights.entrySet()) {
                if (height.getValue() > mostGaps) {
                    doorY = height.getKey();
                    mostGaps = height.getValue();
                }
            }
            LOGGER.info("[BloodRushDebug] Selected door Y: {} ({} gaps)", doorY, mostGaps);
            for (var candidates : gaps.values()) {
                Door door = candidates.get(doorY);
                if (door != null) register(door);
            }
        }

        private void register(Door door) {
            BlockPos pos = door.pos();
            if (!counter.discover(pos.asLong(), door.type())) return;
            if (door.type() == BloodRushCounter.DoorType.WITHER) witherFound++;
            else bloodFound++;
            var blocks = new ArrayList<BlockPos>();
            blocks.add(pos);
            for (int step : new int[]{-1, 1}) {
                for (int offset = step; Math.abs(offset) <= 4; offset += step) {
                    BlockPos neighbor = pos.above(offset);
                    if (!level.getBlockState(neighbor).is(door.block())) break;
                    blocks.add(neighbor);
                }
            }
            closedColumns.put(pos, blocks);
            LOGGER.info("[BloodRushDebug] {} door at {} block={} column={}", door.type(), pos.toShortString(),
                    BuiltInRegistries.BLOCK.getKey(door.block()), blocks);
        }

        void checkOpenDoors() {
            var iterator = closedColumns.entrySet().iterator();
            while (iterator.hasNext()) {
                var door = iterator.next();
                if (!loaded(door.getKey()) || !door.getValue().stream().allMatch(pos -> level.getBlockState(pos).isAir())) continue;
                counter.markOpened(door.getKey().asLong());
                iterator.remove();
                logTotals("air at " + door.getKey().toShortString());
            }
        }

        private String blockKey(BlockPos pos) { return BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString(); }

        private boolean loaded(BlockPos pos) { return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null; }

        void logTotals(String source) {
            var counts = counter.counts(cells.cardinality());
            LOGGER.info("[BloodRushDebug] {}: scanned {}/{}, detected {} wither and {} blood, remaining {} wither + {} blood = {}",
                    source, cells.cardinality(), BloodRushCounter.CELLS, witherFound, bloodFound,
                    counts.wither(), counts.blood(), counts.blood() != 0 && status() != null ? "?" : counts.left());
        }
    }
}
