package dev.hyperionoverlay;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.mojang.blaze3d.vertex.PoseStack;

final class HitBoxRenderer {
    private static final RenderStateDataKey<State> BOXES = RenderStateDataKey.create(() -> "Hyperion hit boxes");
    private static final RenderType TYPE = RenderType.create("hyperion_hit_boxes", RenderSetup.builder(
            RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("hyperion_overlay", "pipeline/hit_boxes"))
                    .withDepthStencilState(Optional.empty()).build()).createRenderSetup());
    private record State(List<AABB> boxes, OverlayConfig.OutlineStyle style, double thickness, int fill, int edge) {}

    static void extract(LevelExtractionContext context) {
        context.levelState().setData(BOXES, null);
        Minecraft mc = Minecraft.getInstance();
        var config = HyperionOverlayClient.config;
        if (mc.level == null || !config.hitOutlines || mc.gui.hud.isHidden() || HitPreview.count(mc) <= 0) return;
        float partialTick = context.deltaTracker().getGameTimeDeltaPartialTick(false);
        List<AABB> boxes = new ArrayList<>();
        for (var entity : mc.level.entitiesForRendering()) {
            if (!HitPreview.shouldOutline(entity)) continue;
            Vec3 delta = entity.getPosition(partialTick).subtract(entity.position());
            boxes.add(entity.getBoundingBox().move(delta).inflate(0.02));
        }
        if (!boxes.isEmpty()) context.levelState().setData(BOXES, new State(List.copyOf(boxes), config.outlineStyle,
                config.outlineThickness, ((int) Math.round(config.fillOpacity * 255) << 24) | config.hitOutlineColor,
                0xFF000000 | config.hitOutlineColor));
    }

    static void render(LevelRenderContext context) {
        State state = context.levelState().getData(BOXES);
        if (state == null) return;
        Vec3 camera = context.levelState().cameraRenderState.pos;
        var poses = context.poseStack();
        poses.pushPose();
        try {
            context.submitNodeCollector().submitCustomGeometry(poses, TYPE, (pose, buffer) -> {
                if (state.style != OverlayConfig.OutlineStyle.OUTLINE && (state.fill >>> 24) != 0)
                    for (AABB box : state.boxes) box(pose, buffer, box.move(-camera.x, -camera.y, -camera.z), state.fill);
                if (state.style != OverlayConfig.OutlineStyle.FILLED)
                    for (AABB box : state.boxes) edges(pose, buffer, box.move(-camera.x, -camera.y, -camera.z), state.thickness, state.edge);
            });
        } finally {
            poses.popPose();
        }
    }

    private static void edges(PoseStack.Pose pose, VertexConsumer out, AABB b, double thickness, int color) {
        double h = thickness / 2;
        for (double y : new double[]{b.minY, b.maxY}) for (double z : new double[]{b.minZ, b.maxZ})
            box(pose, out, new AABB(b.minX, y-h, z-h, b.maxX, y+h, z+h), color);
        for (double x : new double[]{b.minX, b.maxX}) for (double z : new double[]{b.minZ, b.maxZ})
            box(pose, out, new AABB(x-h, b.minY, z-h, x+h, b.maxY, z+h), color);
        for (double x : new double[]{b.minX, b.maxX}) for (double y : new double[]{b.minY, b.maxY})
            box(pose, out, new AABB(x-h, y-h, b.minZ, x+h, y+h, b.maxZ), color);
    }

    private static void box(PoseStack.Pose pose, VertexConsumer out, AABB b, int color) {
        float x = (float)b.minX, X = (float)b.maxX, y = (float)b.minY, Y = (float)b.maxY, z = (float)b.minZ, Z = (float)b.maxZ;
        quad(pose,out,color,x,y,z, X,y,z, X,Y,z, x,Y,z);
        quad(pose,out,color,X,y,Z, x,y,Z, x,Y,Z, X,Y,Z);
        quad(pose,out,color,x,y,Z, x,y,z, x,Y,z, x,Y,Z);
        quad(pose,out,color,X,y,z, X,y,Z, X,Y,Z, X,Y,z);
        quad(pose,out,color,x,Y,z, X,Y,z, X,Y,Z, x,Y,Z);
        quad(pose,out,color,x,y,Z, X,y,Z, X,y,z, x,y,z);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer out, int color,
            float x1,float y1,float z1,float x2,float y2,float z2,float x3,float y3,float z3,float x4,float y4,float z4) {
        out.addVertex(pose,x1,y1,z1).setColor(color);
        out.addVertex(pose,x2,y2,z2).setColor(color);
        out.addVertex(pose,x3,y3,z3).setColor(color);
        out.addVertex(pose,x4,y4,z4).setColor(color);
    }
}
