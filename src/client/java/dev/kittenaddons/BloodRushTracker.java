package dev.kittenaddons;

import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.block.Block;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class BloodRushTracker {
    private static final Logger LOGGER = LoggerFactory.getLogger("kittenaddons");
    private static final int GRID_ORIGIN = -185;
    private static final int CELL_SIZE = 32;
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
            LOGGER.info("[BloodRushDebug] Scan starting: grid anchor x={} z={}, spacing={}, door probe y={}–{}",
                    GRID_ORIGIN, GRID_ORIGIN, CELL_SIZE, BloodRushWorldScan.MIN_Y, BloodRushWorldScan.MAX_Y);
        }
        if (elapsed >= 0) run.elapsed = elapsed;
    }

    static void tick(Minecraft mc) {
        if (!enabled() || run == null || run.level == null || mc.player == null || run.floor == null) return;
        long now = now();
        if (now - run.lastScan >= SCAN_INTERVAL_MS) {
            var item = mc.player.getInventory().getItem(8);
            var map = item.is(Items.FILLED_MAP) ? MapItem.getSavedData(item, run.level) : null;
            if (!run.worldScanStable) run.scanWorld();
            if (run.cells.cardinality() == BloodRushCounter.CELLS && run.witherFound == 0) run.scanMap(map == null ? null : map.colors);
            run.lastScan = now;
        }
        run.checkOpenDoors();
    }

    static void receive(Component message, boolean overlay) {
        if (overlay || !enabled() || run == null) return;
        var type = BloodRushCounter.parse(message.getString());
        if (type == null) return;
        boolean missed = type == BloodRushCounter.DoorType.WITHER && run.counter.counts(run.cells.cardinality()).wither() == 0;
        if (run.counter.receive(type, now())) {
            if (missed) LOGGER.info("[BloodRushDebug] scan missed a wither door");
            run.logTotals("chat " + type);
        }
    }

    static BloodRushCounter.Display display() {
        if (!enabled() || run == null) return null;
        var settings = KittenAddonsClient.config.bloodRush;
        if (settings.hideAfterBlood && run.counter.hidden(now())) return null;
        var counts = run.counter.counts(run.cells.cardinality());
        String status = run.status();
        if (status != null) return BloodRushCounter.unknown(status);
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

    private static final class Run {
        ClientLevel level;
        String floor;
        int elapsed = -1;
        final BloodRushCounter counter = new BloodRushCounter();
        final BitSet cells = new BitSet(BloodRushCounter.CELLS);
        final Set<BlockPos> scannedGaps = new HashSet<>();
        final Set<BlockPos> worldDoorGaps = new HashSet<>();
        final Map<BlockPos, Set<Block>> unknownDoors = new HashMap<>();
        final Map<Integer, Integer> heights = new TreeMap<>();
        final Map<BlockPos, List<BlockPos>> closedColumns = new HashMap<>();
        final Map<BloodRushMap.Pixel, Integer> mapColors = new HashMap<>();
        final Set<BloodRushMap.Pixel> mapWitherDoors = new HashSet<>();
        BloodRushMap.Layout mapLayout;
        String mapStatus;
        long lastScan;
        long lastHudLog;
        boolean attemptedScan;
        boolean worldScanStable;
        Integer doorY;
        int witherFound;
        int bloodFound;
        final Map<BlockPos, BloodRushWorldScan.Door> bloodCandidates = new HashMap<>();
        BloodRushWorldScan.Door selectedBlood;
        boolean allowFallback;

        Run(ClientLevel level, long now) {
            this.level = level;
            lastScan = now - SCAN_INTERVAL_MS;
            lastHudLog = now - HUD_LOG_INTERVAL_MS;
        }

        String status() {
            if (counter.bloodOpened()) return null;
            if (counter.scanIncomplete()) return "scan incomplete";
            if (!attemptedScan) return "waiting for dungeon";
            if (counter.mapHasDoors() && witherFound == 0) return null;
            int scanned = cells.cardinality();
            if (scanned < BloodRushCounter.CELLS) return "scanning " + scanned + "/" + BloodRushCounter.CELLS;
            return counter.foundDoors() ? null : "no doors found";
        }

        void scanWorld() {
            int previousCells = cells.cardinality();
            var previousHeights = new TreeMap<>(heights);
            int grid = BloodRushCounter.GRID_SIZE;
            for (int row = 0; row < grid; row++) {
                for (int column = 0; column < grid; column++) {
                    int x = GRID_ORIGIN + column * CELL_SIZE;
                    int z = GRID_ORIGIN + row * CELL_SIZE;
                    boolean east = column + 1 == grid || sampleGap(new BlockPos(x + CELL_SIZE / 2, 0, z), true);
                    boolean south = row + 1 == grid || sampleGap(new BlockPos(x, 0, z + CELL_SIZE / 2), false);
                    if (east && south && loaded(new BlockPos(x, 0, z))) cells.set(row * grid + column);
                }
            }
            if (cells.cardinality() == BloodRushCounter.CELLS && witherFound == 0 && bloodCandidates.isEmpty()) allowFallback = true;
            selectBlood();
            boolean heightsChanged = !previousHeights.equals(heights);
            if (!attemptedScan || heightsChanged) LOGGER.info("[BloodRushDebug] Observed door heights (Y=gap count): {}", heights);
            if (heightsChanged) selectDoorHeight();
            boolean complete = cells.cardinality() == BloodRushCounter.CELLS && previousCells == cells.cardinality();
            boolean firstScan = !attemptedScan;
            attemptedScan = true;
            worldScanStable = complete && !heightsChanged && witherFound > 0 && bloodFound > 0;
            if (worldScanStable) {
                logTotals("scan stable");
            } else if (firstScan || heightsChanged || previousCells != cells.cardinality()) {
                logTotals("scan progress");
            }
        }

        private boolean sampleGap(BlockPos gap, boolean east) {
            var chunk = level.getChunkSource().getChunkNow(gap.getX() >> 4, gap.getZ() >> 4);
            if (chunk == null) return scannedGaps.contains(gap);
            if (worldDoorGaps.contains(gap)) return true;
            boolean firstSample = scannedGaps.add(gap);
            var scan = BloodRushWorldScan.scan(chunk, gap, east, firstSample);
            if (firstSample) {
                LOGGER.info("[BloodRushDebug] gap ({}, {}): {}", gap.getX(), gap.getZ(), scan.histogram());
            }
            for (var candidate : scan.doors()) {
                if (candidate.type() == null && unknownDoors.computeIfAbsent(gap, ignored -> new HashSet<>()).add(candidate.block())) {
                    LOGGER.info("[BloodRushDebug] unknown door type: {} at {} (gap {}, {})",
                            BloodRushWorldScan.blockId(candidate.block()), candidate.pos().toShortString(), gap.getX(), gap.getZ());
                }
            }
            var door = scan.doors().stream().filter(candidate -> candidate.type() != null && (candidate.pos().getY() == 69 || allowFallback))
                    .min(Comparator.comparingInt(candidate -> Math.abs(candidate.pos().getY() - 69)))
                    .orElse(null);
            if (door != null) {
                worldDoorGaps.add(gap);
                if (door.type() == BloodRushCounter.DoorType.BLOOD) bloodCandidates.put(gap, door);
                else register(door);
            } else if (firstSample) {
                LOGGER.info("[BloodRushDebug] Door probe miss at x={}, z={}: y=69 {}, y=99 {}", gap.getX(), gap.getZ(),
                        BloodRushWorldScan.blockId(chunk.getBlockState(gap.atY(69)).getBlock()),
                        BloodRushWorldScan.blockId(chunk.getBlockState(gap.atY(99)).getBlock()));
            }
            return true;
        }

        private void selectBlood() {
            if (bloodCandidates.isEmpty()) return;
            var best = bloodCandidates.values().stream().max(Comparator.comparingInt(this::redRoomScore)).orElseThrow();
            if (selectedBlood != null && !selectedBlood.pos().equals(best.pos())) {
                counter.removeBlood(selectedBlood.pos().asLong());
                closedColumns.remove(selectedBlood.pos());
                bloodFound = 0;
            }
            if (selectedBlood == null || !selectedBlood.pos().equals(best.pos())) {
                selectedBlood = best;
                register(best);
            }
            for (var door : bloodCandidates.values()) {
                if (!door.pos().equals(best.pos())) LOGGER.info("[BloodRushDebug] rejected {} at {}: adjacent room has fewer red terracotta blocks", BloodRushWorldScan.blockId(door.block()), door.pos().toShortString());
            }
        }

        private int redRoomScore(BloodRushWorldScan.Door door) {
            int x = door.pos().getX(), z = door.pos().getZ();
            boolean east = Math.floorMod(x - GRID_ORIGIN, CELL_SIZE) != 0;
            int best = 0;
            for (int direction : new int[]{-1, 1}) {
                int cx = x + (east ? direction * 16 : 0);
                int cz = z + (east ? 0 : direction * 16);
                int count = 0;
                for (int dx = -15; dx <= 15; dx++) for (int dz = -15; dz <= 15; dz++) {
                    var pos = new BlockPos(cx + dx, 0, cz + dz);
                    if (!loaded(pos)) continue;
                    var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
                    for (int y = BloodRushWorldScan.MIN_Y; y <= BloodRushWorldScan.MAX_Y; y++)
                        if (chunk.getBlockState(pos.atY(y)).is(net.minecraft.world.level.block.Blocks.DYED_TERRACOTTA.red())) count++;
                }
                best = Math.max(best, count);
            }
            return best;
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
        }

        private void register(BloodRushWorldScan.Door door) {
            BlockPos pos = door.pos();
            if (!counter.discover(pos.asLong(), door.type())) return;
            if (door.type() == BloodRushCounter.DoorType.WITHER) witherFound++;
            else bloodFound++;
            heights.merge(pos.getY(), 1, Integer::sum);
            closedColumns.put(pos, door.face());
            String block = BloodRushWorldScan.blockId(door.block());
            LOGGER.info("[BloodRushDebug] Door height candidate: {} at {} block={}", door.type(), pos.toShortString(), block);
            LOGGER.info("[BloodRushDebug] {} door at {} block={} face={}", door.type(), pos.toShortString(), block, door.face());
        }

        void scanMap(byte[] colors) {
            if (colors == null) {
                logMapStatus("waiting for slot 9 map data");
                return;
            }
            var scan = BloodRushMap.scan(colors);
            if (scan == null) {
                logMapStatus("no green entrance tile in slot 9 map data");
                return;
            }
            if (!scan.layout().equals(mapLayout)) {
                mapLayout = scan.layout();
                LOGGER.info("[BloodRushDebug] Dungeon map layout: tile={} stride={} origin=({}, {})",
                        mapLayout.roomSize(), mapLayout.stride(), mapLayout.x(), mapLayout.z());
            }
            mapStatus = null;
            boolean blood = false;
            int witherLocked = 0;
            for (var entry : scan.doors().entrySet()) {
                var pixel = entry.getKey();
                int color = entry.getValue();
                var previous = mapColors.get(pixel);
                if (previous == null || previous != color) {
                    LOGGER.info("[BloodRushDebug] map door pixel ({}, {}): colour ID {}", pixel.x(), pixel.z(), color);
                }
                if (BloodRushMap.wither(color)) {
                    mapWitherDoors.add(pixel);
                    witherLocked++;
                }
                blood |= BloodRushMap.blood(color);
            }
            boolean changed = !mapColors.equals(scan.doors());
            mapColors.clear();
            mapColors.putAll(scan.doors());
            counter.observeMap(mapWitherDoors.size(), blood);
            if (!mapWitherDoors.isEmpty()) logMapStatus("map fallback used after scanning 36 cells with zero coal doors");
            if (changed) {
                LOGGER.info("[BloodRushDebug] map scan: {} black wither pixels ({} seen this run), red blood door={}, wither source={}",
                        witherLocked, mapWitherDoors.size(), blood, witherFound > 0 ? "world" : "map fallback");
            }
        }

        private void logMapStatus(String status) {
            if (!status.equals(mapStatus)) LOGGER.info("[BloodRushDebug] Dungeon map: {}", status);
            mapStatus = status;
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

        private boolean loaded(BlockPos pos) { return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null; }

        void logTotals(String source) {
            var counts = counter.counts(cells.cardinality());
            LOGGER.info("[BloodRushDebug] {}: scanned {}/{}, detected {} wither and {} blood, remaining {} wither + {} blood = {}",
                    source, cells.cardinality(), BloodRushCounter.CELLS, witherFound, bloodFound,
                    counts.wither(), counts.blood(), status() != null ? "?" : counts.left());
        }
    }
}
