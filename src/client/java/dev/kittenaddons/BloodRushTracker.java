package dev.kittenaddons;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BloodRushTracker {
    private static final Logger LOGGER = LoggerFactory.getLogger("kittenaddons");
    private static final int GRID_ORIGIN = -185;
    private static final int CELL_SIZE = 32;
    private static final int SIZE = BloodRushCounter.GRID_SIZE;
    private static final long HUD_LOG_INTERVAL_MS = 5000;
    private static Run run;

    private BloodRushTracker() {}

    static void initialize() {
        ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
            if (run != null && run.level == level) run.chunkChanged(chunk.getPos().x(), chunk.getPos().z());
        });
        LOGGER.info("[BloodRushDebug] Module initialised");
    }

    public static void blockChanged(ClientLevel level, BlockPos pos) {
        if (run != null && run.level == level && pos.getY() >= 68 && pos.getY() <= 72) {
            if (run.route.isEmpty()) run.chunkChanged(pos.getX() >> 4, pos.getZ() >> 4);
            else run.routeChanged(pos);
        }
    }

    static boolean enabled() { return KittenAddonsClient.config.bloodRush.enabled; }

    static void clear() { run = null; }

    static void world(ClientLevel level) {
        if (run == null || run.level == level) return;
        if (run.level == null) { run.level = level; run.seedCells(); }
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
                    GRID_ORIGIN, GRID_ORIGIN, CELL_SIZE, 69, 72);
        }
        if (elapsed >= 0) run.elapsed = elapsed;
    }

    static void tick(Minecraft mc) {
        if (!enabled() || run == null || run.level == null || mc.player == null || run.floor == null) return;
        if (run.counter.bloodOpened()) return;
        var item = mc.player.getInventory().getItem(8);
        var map = item.is(Items.FILLED_MAP) ? MapItem.getSavedData(item, run.level) : null;
        run.updateMap(map == null ? null : map.colors);
        run.scan();
        run.watch();
    }

    static void receive(Component message, boolean overlay) {
        if (overlay || !enabled() || run == null) return;
        var type = BloodRushCounter.parse(message.getString());
        if (type == null) return;
        if (run.counter.bloodOpened()) return;
        long time = now();
        if (type == BloodRushCounter.DoorType.WITHER) {
            var player = Minecraft.getInstance().player;
            if (player != null) run.messages.add(new Opening(time, player.position()));
        } else {
            run.watch();
            run.audit();
        }
        boolean missed = type == BloodRushCounter.DoorType.WITHER
                && run.counter.counts(0).wither() == 0 && run.counter.uncorrectedRemaining() == 0;
        run.counter.receive(type, time);
        if (missed) LOGGER.info("[BloodRushDebug] scan missed a wither door");
        run.logTotals("chat " + type);
    }

    static BloodRushCounter.Display display() {
        if (!enabled() || run == null) return null;
        var settings = KittenAddonsClient.config.bloodRush;
        if (settings.hideAfterBlood && run.counter.hidden(now())) return null;
        var counts = run.counts();
        if (!run.counter.bloodOpened() && run.route.isEmpty()) {
            if (run.floor == null) return BloodRushCounter.unknown("waiting for dungeon");
            if (run.counter.scanIncomplete()) return BloodRushCounter.unknown("scan incomplete");
            if (!run.counter.foundDoors() && run.complete()) return BloodRushCounter.unknown("no doors found");
            var display = BloodRushCounter.display(settings, counts);
            return new BloodRushCounter.Display(display.main(), display.detail() == null
                    ? "estimate" : display.detail() + " \u00b7 estimate");
        }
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

    private record Opening(long time, Vec3 position) {}

    private static final class Run {
        ClientLevel level;
        String floor;
        int elapsed = -1;
        final BloodRushCounter counter = new BloodRushCounter(KittenAddonsClient.config.bloodRush.witherOffset);
        boolean countLogged;
        final Set<Integer> cells = new HashSet<>();
        final Set<BloodRushRoute.Gap> pending = new LinkedHashSet<>();
        final Set<BloodRushRoute.Gap> changedRouteGaps = new HashSet<>();
        final Map<BloodRushRoute.Gap, BlockPos> gaps = new HashMap<>();
        final Map<BloodRushRoute.Gap, BloodRushWorldScan.Door> doors = new HashMap<>();
        final Map<BloodRushRoute.Gap, Boolean> passages = new HashMap<>();
        final Set<BloodRushRoute.Gap> opened = new HashSet<>();
        final Set<BloodRushRoute.Gap> matched = new HashSet<>();
        final Set<BloodRushRoute.Gap> loggedOffPath = new HashSet<>();
        final Set<BloodRushRoute.Gap> loggedHistograms = new HashSet<>();
        final Set<BloodRushMap.Pixel> mapWithers = new HashSet<>();
        final ArrayDeque<Opening> messages = new ArrayDeque<>();
        Set<BloodRushRoute.Gap> route = Set.of();
        BloodRushMap.Rooms rooms;
        byte[] mapSnapshot;
        long lastHudLog;

        Run(ClientLevel level, long now) {
            this.level = level;
            lastHudLog = now - HUD_LOG_INTERVAL_MS;
            for (int cell = 0; cell < BloodRushCounter.CELLS; cell++) {
                BlockPos center = center(cell);
                if (cell % SIZE + 1 < SIZE) gaps.put(new BloodRushRoute.Gap(cell, cell + 1), center.offset(16, 0, 0));
                if (cell / SIZE + 1 < SIZE) gaps.put(new BloodRushRoute.Gap(cell, cell + SIZE), center.offset(0, 0, 16));
            }
            pending.addAll(gaps.keySet());
            if (level != null) seedCells();
        }

        private BlockPos center(int cell) {
            return new BlockPos(GRID_ORIGIN + CELL_SIZE * (cell % SIZE), 69, GRID_ORIGIN + CELL_SIZE * (cell / SIZE));
        }

        void seedCells() {
            for (int cell = 0; cell < BloodRushCounter.CELLS; cell++) if (loaded(center(cell))) cells.add(cell);
        }

        void chunkChanged(int x, int z) {
            if (!route.isEmpty()) return;
            for (int cell = 0; cell < BloodRushCounter.CELLS; cell++) {
                if (inChunk(center(cell), x, z)) cells.add(cell);
            }
            gaps.forEach((gap, pos) -> {
                if (inChunk(pos, x, z)) pending.add(gap);
            });
        }

        private boolean inChunk(BlockPos pos, int x, int z) {
            return pos.getX() >> 4 == x && pos.getZ() >> 4 == z;
        }

        void routeChanged(BlockPos pos) {
            for (var gap : route) {
                BlockPos anchor = gaps.get(gap);
                if (Math.abs(anchor.getX() - pos.getX()) <= 2 && Math.abs(anchor.getZ() - pos.getZ()) <= 2) {
                    changedRouteGaps.add(gap);
                }
            }
        }

        void updateMap(byte[] colors) {
            if (colors == null || Arrays.equals(colors, mapSnapshot)) return;
            mapSnapshot = colors.clone();
            var scan = BloodRushMap.scan(colors);
            if (scan == null) return;
            var observed = BloodRushMap.rooms(colors, scan.layout(), floor);
            if (rooms == null) LOGGER.info("[BloodRushDebug] Dungeon map layout: {}", scan.layout());
            if (!route.isEmpty() && (rooms.entrance() != observed.entrance() || rooms.blood() != observed.blood())) {
                if (observed.entrance() < 0 || observed.blood() < 0) return;
                invalidateRoute();
            }
            rooms = observed;
            scan.doors().forEach((pixel, color) -> {
                if (BloodRushMap.wither(color) && mapWithers.add(pixel)) {
                    LOGGER.info("[BloodRushDebug] map door pixel ({}, {}): colour ID {}", pixel.x(), pixel.z(), color);
                }
            });
        }

        void scan() {
            for (var gap : changedRouteGaps) {
                if (!doors.containsKey(gap) && !openPassage(gaps.get(gap))) {
                    invalidateRoute();
                    break;
                }
            }
            changedRouteGaps.clear();
            if (!route.isEmpty()) return;
            var iterator = pending.iterator();
            for (int budget = 4; budget > 0 && iterator.hasNext(); budget--) {
                var gap = iterator.next();
                iterator.remove();
                scanGap(gap);
            }
            resolveRoute();
            if (complete() && !mapWithers.isEmpty() && doors.values().stream().noneMatch(
                    door -> door.type() == BloodRushCounter.DoorType.WITHER)) {
                if (!counter.mapHasDoors()) LOGGER.info("[BloodRushDebug] map fallback used after scanning occupied cells");
                counter.observeMap(mapWithers.size(), false);
            }
            if (complete() && route.isEmpty() && counter.scannedWither() > 0) logInitialCount();
        }

        private void logInitialCount() {
            if (countLogged) return;
            countLogged = true;
            LOGGER.info("[BloodRushDebug] Wither scanned={}, offset={}, shown={}", counter.scannedWither(),
                    counter.offset(), counter.shownInitial());
        }

        private void scanGap(BloodRushRoute.Gap gap) {
            BlockPos pos = gaps.get(gap);
            var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) return;
            boolean east = gap.second() - gap.first() == 1;
            if (KittenAddonsClient.config.bloodRush.verboseDebug && loggedHistograms.add(gap)) {
                LOGGER.info("[BloodRushDebug] gap ({}, {}): {}", pos.getX(), pos.getZ(), BloodRushWorldScan.histogram(chunk, pos, east));
            }
            passages.put(gap, openPassage(pos));
            if (doors.containsKey(gap)) return;
            var door = BloodRushWorldScan.face(chunk, pos, east);
            if (door == null) return;
            doors.put(gap, door);
            counter.discover((long) gap.first() * BloodRushCounter.CELLS + gap.second(), door.type());
            LOGGER.info("[BloodRushDebug] {} door at {} block={} connects {}\u2194{}", door.type(),
                    coordinates(door.pos()), BloodRushWorldScan.blockId(door.block()), gap.first(), gap.second());
        }

        private void resolveRoute() {
            if (rooms == null || rooms.entrance() < 0 || rooms.blood() < 0) return;
            var links = new LinkedHashSet<>(rooms.links().keySet());
            links.addAll(doors.keySet());
            passages.forEach((gap, open) -> { if (open) links.add(gap); });
            links.removeIf(gap -> !rooms.cells().contains(gap.first()) || !rooms.cells().contains(gap.second()));
            links.removeIf(gap -> (isBloodDoor(gap) || BloodRushMap.blood(rooms.links().getOrDefault(gap, 0)))
                    && gap.first() != rooms.blood() && gap.second() != rooms.blood());
            var merged = new HashSet<>(rooms.merged());
            merged.removeAll(doors.keySet());
            var candidate = BloodRushRoute.shortest(rooms.entrance(), rooms.blood(), links, merged);
            if (candidate.isEmpty()) return;
            for (var gap : candidate) {
                int color = rooms.links().getOrDefault(gap, 0);
                if (!doors.containsKey(gap) && (BloodRushMap.wither(color) || BloodRushMap.blood(color)
                        || !Boolean.TRUE.equals(passages.get(gap)))) return;
            }
            if (candidate.stream().noneMatch(this::isBloodDoor)) return;
            route = candidate;
            int total = (int) route.stream().filter(gap -> doors.containsKey(gap)
                    && doors.get(gap).type() == BloodRushCounter.DoorType.WITHER).count();
            counter.setRouteTotal(total);
            countLogged = false;
            logInitialCount();
            pending.clear();
            doors.forEach((gap, door) -> {
                if (door.type() == BloodRushCounter.DoorType.WITHER && !route.contains(gap) && loggedOffPath.add(gap)) {
                    LOGGER.info("[BloodRushDebug] off-path wither door at {} (connects {}\u2194{})",
                            coordinates(door.pos()), gap.first(), gap.second());
                }
            });
            logTotals("rush path resolved");
        }

        private boolean isBloodDoor(BloodRushRoute.Gap gap) {
            var door = doors.get(gap);
            return door != null && door.type() == BloodRushCounter.DoorType.BLOOD;
        }

        private boolean openPassage(BlockPos pos) {
            return level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir()
                    && level.getBlockState(pos.below()).blocksMotion();
        }

        private void invalidateRoute() {
            route = Set.of();
            counter.setRouteTotal(-1);
            pending.addAll(gaps.keySet());
            LOGGER.info("[BloodRushDebug] rush path invalidated");
        }

        boolean complete() {
            if (rooms == null) return cells.size() == BloodRushCounter.CELLS && passages.size() == gaps.size();
            return BloodRushRoute.complete(rooms.cells(), cells) && gaps.keySet().stream()
                    .filter(gap -> rooms.cells().contains(gap.first()) && rooms.cells().contains(gap.second()))
                    .allMatch(passages::containsKey);
        }

        BloodRushCounter.Counts counts() {
            if (route.isEmpty() || counter.bloodOpened()) return counter.counts(cells.size());
            return counter.counts(cells.size());
        }

        void watch() {
            long time = now();
            while (!messages.isEmpty() && time - messages.peek().time() > 3000) messages.remove();
            Set<BloodRushRoute.Gap> watched = route.isEmpty() ? doors.keySet() : route;
            var newlyOpened = new HashSet<BloodRushRoute.Gap>();
            for (var gap : watched) {
                var door = doors.get(gap);
                if (door == null || !loaded(door.pos()) || opened.contains(gap)) continue;
                if (door.face().stream().allMatch(pos -> level.getBlockState(pos).isAir())) {
                    opened.add(gap);
                    if (door.type() == BloodRushCounter.DoorType.WITHER) newlyOpened.add(gap);
                }
            }
            while (!newlyOpened.isEmpty() && !messages.isEmpty()) {
                var message = messages.remove();
                var nearest = newlyOpened.stream().min(Comparator.comparingDouble(gap ->
                        Vec3.atCenterOf(doors.get(gap).pos()).distanceToSqr(message.position()))).orElseThrow();
                matched.add(nearest);
                newlyOpened.remove(nearest);
            }
        }

        void audit() {
            var counted = route.isEmpty() ? doors.keySet() : route;
            for (var gap : counted) {
                var door = doors.get(gap);
                if (door == null || door.type() != BloodRushCounter.DoorType.WITHER) continue;
                LOGGER.info("[BloodRushDebug] AUDIT: wither door at {} matched chat: {}", coordinates(door.pos()), matched.contains(gap));
                if (!opened.contains(gap)) LOGGER.info("[BloodRushDebug] AUDIT: counted but never opened: {}", coordinates(door.pos()));
            }
        }

        private boolean loaded(BlockPos pos) {
            return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
        }

        private String coordinates(BlockPos pos) { return pos.getX() + "," + pos.getY() + "," + pos.getZ(); }

        void logTotals(String source) {
            var counts = counts();
            LOGGER.info("[BloodRushDebug] {}: {} wither + {} blood = {}{}", source, counts.wither(),
                    counts.blood(), counts.left(), route.isEmpty() && !counter.bloodOpened() ? " (estimate)" : "");
        }
    }
}
