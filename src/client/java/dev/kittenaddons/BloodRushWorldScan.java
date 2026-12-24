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


final class BloodRushWorldScan {
    static final int MIN_Y = 60;
    static final int MAX_Y = 110;
    private static final int HALF_STRIP = 3;
    private static final int[] CENTER_OFFSETS = {0, -1, 1};

    record Door(BlockPos pos, Block block, BloodRushCounter.DoorType type, List<BlockPos> face) {}

    private BloodRushWorldScan() {}

    static Door face(LevelChunk chunk, BlockPos gap, boolean east) {
        for (int center : CENTER_OFFSETS) {
            BlockPos anchor = pos(gap, east, 0, center, 69);
            Block block = chunk.getBlockState(anchor).getBlock();
            if (block != Blocks.COAL_BLOCK && block != Blocks.DYED_TERRACOTTA.red()) continue;
            var face = new ArrayList<BlockPos>(12);
            for (int y = 69; y <= 72; y++) {
                for (int lane = center - 1; lane <= center + 1; lane++) {
                    face.add(pos(gap, east, 0, lane, y));
                }
            }
            if (face.stream().allMatch(position -> chunk.getBlockState(position).is(block))) {
                var type = block == Blocks.COAL_BLOCK ? BloodRushCounter.DoorType.WITHER : BloodRushCounter.DoorType.BLOOD;
                return new Door(anchor, block, type, face);
            }
        }
        return null;
    }

    static String histogram(LevelChunk chunk, BlockPos gap, boolean east) {
        Map<Block, Integer> counts = new HashMap<>();
        var probe = new BlockPos.MutableBlockPos();
        for (int y = MIN_Y; y <= MAX_Y; y++) {
            for (int lane = -HALF_STRIP; lane <= HALF_STRIP; lane++) {
                probe.set(gap.getX() + (east ? 0 : lane), y, gap.getZ() + (east ? lane : 0));
                counts.merge(chunk.getBlockState(probe).getBlock(), 1, Integer::sum);
            }
        }
        return counts.entrySet().stream()
                .sorted(Map.Entry.<Block, Integer>comparingByValue().reversed().thenComparing(entry -> blockId(entry.getKey())))
                .map(entry -> blockId(entry.getKey()) + " x" + entry.getValue()).collect(Collectors.joining(", "));
    }

    static String blockId(Block block) { return BuiltInRegistries.BLOCK.getKey(block).toString(); }

    private static BlockPos pos(BlockPos gap, boolean east, int depth, int lane, int y) {
        return east ? new BlockPos(gap.getX() + depth, y, gap.getZ() + lane)
                : new BlockPos(gap.getX() + lane, y, gap.getZ() + depth);
    }
}
