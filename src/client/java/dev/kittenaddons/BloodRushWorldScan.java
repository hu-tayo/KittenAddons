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
import net.minecraft.world.level.material.MapColor;

final class BloodRushWorldScan {
    static final int MIN_Y = 60;
    static final int MAX_Y = 110;
    private static final int HALF_STRIP = 3;
    private static final int[] DEPTH_OFFSETS = {0, -1, 1, -2, 2};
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
            for (int row = 0; row + 2 < states.length; row++) {
                BlockState state = states[row][lane];
                if (!state.blocksMotion()) continue;
                Block block = state.getBlock();
                if (row > 0 && matchingRow(states[row - 1], lane, block)) continue;
                int height = 0;
                while (row + height < states.length && matchingRow(states[row + height], lane, block)) height++;
                if (height < 3 || height > 5 || !hasJambs(states, row, lane, height, block)) continue;
                int y = row + MIN_Y;
                BlockPos anchor = pos(gap, east, depth, center, y);
                if (!state.isCollisionShapeFullBlock(chunk, anchor)) continue;
                var face = new ArrayList<BlockPos>();
                for (int dy = 0; dy < height; dy++) {
                    for (int dx = -1; dx <= 1; dx++) face.add(pos(gap, east, depth, center + dx, y + dy));
                }
                doors.add(new Door(anchor, block, classify(block, state.getMapColor(chunk, anchor)), face));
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

    private static BloodRushCounter.DoorType classify(Block block, MapColor color) {
        if (block == Blocks.COAL_BLOCK || color == MapColor.COLOR_BLACK || color == MapColor.TERRACOTTA_BLACK) {
            return BloodRushCounter.DoorType.WITHER;
        }
        if (block == Blocks.DYED_TERRACOTTA.red() || color == MapColor.COLOR_RED || color == MapColor.TERRACOTTA_RED) {
            return BloodRushCounter.DoorType.BLOOD;
        }
        int red = color.col >> 16 & 255;
        int green = color.col >> 8 & 255;
        int blue = color.col & 255;
        if (color != MapColor.NONE && Math.max(red, Math.max(green, blue)) <= 50) return BloodRushCounter.DoorType.WITHER;
        if (red >= 100 && red * 2 > green * 3 && red * 2 > blue * 3) return BloodRushCounter.DoorType.BLOOD;
        return null;
    }

    static String blockId(Block block) { return BuiltInRegistries.BLOCK.getKey(block).toString(); }

    private static BlockPos pos(BlockPos gap, boolean east, int depth, int lane, int y) {
        return east ? new BlockPos(gap.getX() + depth, y, gap.getZ() + lane)
                : new BlockPos(gap.getX() + lane, y, gap.getZ() + depth);
    }
}
