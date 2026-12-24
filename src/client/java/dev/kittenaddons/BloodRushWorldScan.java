package dev.kittenaddons;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;


final class BloodRushWorldScan {
    static final int MIN_Y = 60;
    static final int MAX_Y = 110;
    private static final int HALF_STRIP = 3;
    private static final int[] DEPTH_OFFSETS = {0};
    private static final int[] CENTER_OFFSETS = {0, -1, 1};

    record Door(BlockPos pos, Block block, BloodRushCounter.DoorType type, List<BlockPos> face) {}
    record Scan(List<Door> doors, String histogram) {}

    private BloodRushWorldScan() {}

    static Scan scan(LevelChunk chunk, BlockPos gap, boolean east, boolean logHistogram) {
        Map<Block, Integer> histogram = logHistogram ? new HashMap<>() : null;
        var doors = new ArrayList<Door>();
        var probe = new BlockPos.MutableBlockPos();
        for (int depth : DEPTH_OFFSETS) {
            var states = new BlockState[MAX_Y - MIN_Y + 1][HALF_STRIP * 2 + 1];
            for (int y = MIN_Y; y <= MAX_Y; y++) {
                for (int lane = -HALF_STRIP; lane <= HALF_STRIP; lane++) {
                    probe.set(gap.getX() + (east ? depth : lane), y, gap.getZ() + (east ? lane : depth));
                    var state = chunk.getBlockState(probe);
                    states[y - MIN_Y][lane + HALF_STRIP] = state;
                    if (histogram != null) histogram.merge(state.getBlock(), 1, Integer::sum);
                }
            }
            collectDoors(chunk, gap, east, depth, states, doors);
        }
        String summary = histogram == null ? null : histogram.entrySet().stream()
                .sorted(Map.Entry.<Block, Integer>comparingByValue().reversed().thenComparing(entry -> blockId(entry.getKey())))
                .map(entry -> blockId(entry.getKey()) + " x" + entry.getValue()).collect(Collectors.joining(", "));
        return new Scan(doors, summary);
    }

    private static void collectDoors(LevelChunk chunk, BlockPos gap, boolean east, int depth,
                                     BlockState[][] states, List<Door> doors) {
        for (int center : CENTER_OFFSETS) {
            int lane = center + HALF_STRIP;
            for (int row = 0; row + 3 < states.length; row++) {
                BlockState state = states[row][lane];
                Block block = state.getBlock();
                if (block != Blocks.COAL_BLOCK && block != Blocks.DYED_TERRACOTTA.red()) {
                    if (row + 3 < states.length && (block == Blocks.DYED_TERRACOTTA.black() || block == Blocks.WOOL.black())
                            && (row == 0 || !matchingRow(states[row - 1], lane, block))
                            && matchingRow(states[row], lane, block) && matchingRow(states[row + 1], lane, block)
                            && matchingRow(states[row + 2], lane, block) && matchingRow(states[row + 3], lane, block)) {
                        org.slf4j.LoggerFactory.getLogger("kittenaddons").info("[BloodRushDebug] rejected {} at {}: unsupported block", blockId(block), pos(gap, east, depth, center, row + MIN_Y).toShortString());
                    }
                    continue;
                }
                int y = row + MIN_Y;
                if (row > 0 && matchingRow(states[row - 1], lane, block)) continue;
                BlockPos anchor = pos(gap, east, depth, center, y);
                boolean complete = true;
                for (int dy = 0; dy < 4; dy++) complete &= matchingRow(states[row + dy], lane, block);
                if (!complete) {
                    org.slf4j.LoggerFactory.getLogger("kittenaddons").info("[BloodRushDebug] rejected {} at {}: incomplete 3x4 face", blockId(block), anchor.toShortString());
                    continue;
                }
                if (!hasJambs(states, row, lane, 4, block)) continue;
                var face = new ArrayList<BlockPos>();
                for (int dy = 0; dy < 4; dy++) {
                    for (int dx = -1; dx <= 1; dx++) face.add(pos(gap, east, depth, center + dx, y + dy));
                }
                var type = block == Blocks.COAL_BLOCK ? BloodRushCounter.DoorType.WITHER : BloodRushCounter.DoorType.BLOOD;
                doors.add(new Door(anchor, block, type, face));
            }
        }
    }

    private static boolean matchingRow(BlockState[] row, int lane, Block block) {
        return row[lane - 1].is(block) && row[lane].is(block) && row[lane + 1].is(block);
    }

    private static boolean hasJambs(BlockState[][] states, int row, int lane, int height, Block block) {
        int left = 0;
        int right = 0;
        for (int y = row; y < row + height; y++) {
            var lhs = states[y][lane - 2];
            var rhs = states[y][lane + 2];
            if (lhs.blocksMotion() && !lhs.is(block)) left++;
            if (rhs.blocksMotion() && !rhs.is(block)) right++;
        }
        return left >= (height + 1) / 2 && right >= (height + 1) / 2;
    }

    static String blockId(Block block) { return BuiltInRegistries.BLOCK.getKey(block).toString(); }

    private static BlockPos pos(BlockPos gap, boolean east, int depth, int lane, int y) {
        return east ? new BlockPos(gap.getX() + depth, y, gap.getZ() + lane)
                : new BlockPos(gap.getX() + lane, y, gap.getZ() + depth);
    }
}
