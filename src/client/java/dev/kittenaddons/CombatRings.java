package dev.kittenaddons;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Util;

final class CombatRings {
    private record Ring(Vec3 origin, int color, List<Vec3> vertices) {}
    private static final RenderStateDataKey<List<Ring>> RINGS = RenderStateDataKey.create(() -> "KittenAddons combat rings");

    static void extract(LevelExtractionContext context) {
        context.levelState().setData(RINGS, null);
        var mc = Minecraft.getInstance();
        if (!CombatTracker.active(mc) || mc.gui.hud.isHidden()) return;
        var c = KittenAddonsClient.config;
        List<Ring> rings = new ArrayList<>();
        if (c.gyro.enabled && c.gyro.ring && CombatTracker.gyroTarget != null) {
            rings.add(build(context, CombatTracker.gyroTarget, c.gyro.radius, .10, 0xCC000000 | c.gyro.color, false));
        }
        if (c.powerOrb.enabled && c.powerOrb.ring) {
            long now = Util.getMillis();
            for (var orb : CombatTracker.orbs.stream().filter(o -> o.expires() > now).limit(8).toList()) {
                int color = ((int) Math.round(c.powerOrb.opacity * 255) << 24) | orb.label().color();
                rings.add(build(context, orb.position(), c.powerOrb.radius, c.powerOrb.width, color, c.powerOrb.terrain));
            }
        }
        if (!rings.isEmpty()) context.levelState().setData(RINGS, List.copyOf(rings));
    }

    private static Ring build(LevelExtractionContext context, Vec3 point, double radius, double width, int color, boolean terrain) {
        // Same collision-surface search and depth-tested rendering as the Hyperion ring.
        double ground = OverlayRenderer.findGround(context.level(), point.add(0, .05, 0), 0, .1, radius);
        Vec3 origin = new Vec3(point.x, ground, point.z);
        List<Vec3> vertices = new ArrayList<>();
        RingGeometry.emit(radius, width, (x, z) -> {
            double y = ground;
            if (terrain) {
                Vec3 sample = new Vec3(point.x + x, ground + 2, point.z + z);
                double surface = OverlayRenderer.findGround(context.level(), sample, 0, .1, radius);
                if (surface != sample.y) y = surface;
            }
            vertices.add(new Vec3(x, y - ground + .035, z));
        });
        return new Ring(origin, color, List.copyOf(vertices));
    }

    static void render(LevelRenderContext context) {
        List<Ring> rings = context.levelState().getData(RINGS);
        if (rings == null) return;
        Vec3 camera = context.levelState().cameraRenderState.pos;
        var poses = context.poseStack();
        for (Ring ring : rings) {
            poses.pushPose();
            try {
                poses.translate(ring.origin.x - camera.x, ring.origin.y - camera.y, ring.origin.z - camera.z);
                context.submitNodeCollector().submitCustomGeometry(poses, RenderTypes.debugQuads(), (pose, buffer) -> {
                    for (Vec3 v : ring.vertices) buffer.addVertex(pose, (float) v.x, (float) v.y, (float) v.z).setColor(ring.color);
                });
            } finally { poses.popPose(); }
        }
    }
}
