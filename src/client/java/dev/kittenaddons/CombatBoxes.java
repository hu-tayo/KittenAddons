package dev.kittenaddons;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class CombatBoxes {
    private record Box(AABB bounds, int edge, int fill, double width) {}
    private record State(List<Box> visible, List<Box> through) {}
    private static final RenderStateDataKey<State> BOXES = RenderStateDataKey.create(() -> "KittenAddons combat boxes");

    static void extract(LevelExtractionContext context) {
        context.levelState().setData(BOXES, null);
        var mc = Minecraft.getInstance();
        if (!CombatTracker.active(mc) || mc.gui.hud.isHidden()) return;
        var c = KittenAddonsClient.config;
        if ((!c.gyro.enabled || !c.gyro.highlight) && !c.spiritEsp.enabled) return;
        float partial = context.deltaTracker().getGameTimeDeltaPartialTick(false);
        List<Box> visible = new ArrayList<>(), through = new ArrayList<>();
        for (var e : mc.level.entitiesForRendering()) {
            boolean gyro = CombatTracker.gyroHighlighted(mc, e);
            var spirit = SpiritEspTracker.highlighted(mc, e);
            if (!gyro && spirit == null) continue;
            Vec3 delta = e.getPosition(partial).subtract(e.position());
            AABB box = e.getBoundingBox().move(delta).inflate(.025);
            if (gyro) visible.add(new Box(box, 0xFF000000 | c.gyro.highlightColor, 0, c.gyro.highlightWidth));
            if (spirit != null) {
                int color = c.spiritEsp.colors.get(spirit);
                int opacity = (int)Math.round(c.spiritEsp.opacity * 255);
                (c.spiritEsp.throughBlocks ? through : visible).add(new Box(box,
                        0xFF000000 | color, opacity << 24 | color, c.spiritEsp.width));
            }
        }
        if (!visible.isEmpty() || !through.isEmpty())
            context.levelState().setData(BOXES, new State(List.copyOf(visible), List.copyOf(through)));
    }

    static void render(LevelRenderContext context) {
        var state = context.levelState().getData(BOXES);
        if (state == null) return;
        draw(context, state.visible, RenderTypes.debugQuads());
        draw(context, state.through, HitBoxRenderer.TYPE);
    }

    private static void draw(LevelRenderContext context, List<Box> boxes, RenderType type) {
        if (boxes.isEmpty()) return;
        Vec3 camera = context.levelState().cameraRenderState.pos;
        var poses = context.poseStack();
        poses.pushPose();
        try {
            context.submitNodeCollector().submitCustomGeometry(poses, type, (pose, out) -> {
                for (var b : boxes) {
                    AABB shifted = b.bounds.move(-camera.x, -camera.y, -camera.z);
                    if ((b.fill >>> 24) != 0) HitBoxRenderer.box(pose, out, shifted, b.fill);
                    HitBoxRenderer.edges(pose, out, shifted, b.width, b.edge);
                }
            });
        } finally { poses.popPose(); }
    }
}
