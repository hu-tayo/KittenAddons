package dev.kittenaddons;

import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class OverlayRenderer {
    private static final RenderStateDataKey<RingState> RING = RenderStateDataKey.create(() -> "Hyperion range ring");
    private record RingState(Vec3 feet, double radius, double width, int color) {}

    public static void extract(LevelExtractionContext context) {
        HitBoxRenderer.extract(context);
        // Explicitly clear per frame so switching items/worlds cannot leave a stale ring.
        context.levelState().setData(RING, null);
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        OverlayConfig config = KittenAddonsClient.config;
        if (!config.hyperionModuleEnabled || player == null || !config.enabled || player.isSpectator() || !player.isAlive() || mc.gui.hud.isHidden()) return;
        if (!KittenAddonsClient.preview && !KittenAddonsClient.holdingRecognizedBlade(mc)) return;
        float partialTick = context.deltaTracker().getGameTimeDeltaPartialTick(false);
        Vec3 feet = player.getPosition(partialTick);
        double ringY = config.groundToBlocks
                ? findGround(context.level(), feet, player.getBbHeight(), player.getBbWidth(), config.radius())
                : feet.y;
        feet = new Vec3(feet.x, ringY, feet.z);
        int color = ((int) Math.round(config.opacity * 255) << 24) | config.ringColorForCount(HitPreview.count(mc));
        context.levelState().setData(RING, new RingState(feet, config.radius(), config.ringWidth, color));
    }

    static double findGround(net.minecraft.client.multiplayer.ClientLevel level,
                                     Vec3 feet, double playerHeight, double playerWidth, double radius) {
        // Find the highest collision surface underneath the player's footprint.
        // Scan is bounded to seven blocks and never follows terrain above the feet.
        double half = playerWidth / 2.0;
        double best = Double.NEGATIVE_INFINITY;
        int top = (int) Math.floor(feet.y + 0.001);
        for (int y = top; y >= top - 8; y--) {
            for (int x = (int) Math.floor(feet.x - half); x <= (int) Math.floor(feet.x + half); x++) {
                for (int z = (int) Math.floor(feet.z - half); z <= (int) Math.floor(feet.z + half); z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!level.hasChunkAt(pos)) continue;
                    for (AABB box : level.getBlockState(pos).getCollisionShape(level, pos).toAabbs()) {
                        double surface = y + box.maxY;
                        if (surface > feet.y + 0.001 || surface < feet.y - 7.0) continue;
                        if (x + box.maxX <= feet.x - half || x + box.minX >= feet.x + half
                                || z + box.maxZ <= feet.z - half || z + box.minZ >= feet.z + half) continue;
                        best = Math.max(best, surface);
                    }
                }
            }
        }
        return Double.isFinite(best) ? best : feet.y;
    }
    public static void render(LevelRenderContext context) {
        if (!KittenAddonsClient.config.hyperionModuleEnabled) return;
        HitBoxRenderer.render(context);
        RingState ring = context.levelState().getData(RING);
        if (ring == null) return;
        Vec3 camera = context.levelState().cameraRenderState.pos;
        var poses = context.poseStack();
        poses.pushPose();
        try {
            poses.translate(ring.feet.x - camera.x, ring.feet.y - camera.y + 0.035, ring.feet.z - camera.z);
            // Vanilla depth-tested, no-cull position/color pipeline; works with Blaze3D backends.
            context.submitNodeCollector().submitCustomGeometry(poses, RenderTypes.debugQuads(),
                    (pose, buffer) -> RingGeometry.emit(ring.radius, ring.width,
                            (x, z) -> buffer.addVertex(pose, x, 0, z).setColor(ring.color)));
        } finally {
            poses.popPose();
        }
    }
}

