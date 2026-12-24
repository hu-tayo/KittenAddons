package dev.kittenaddons;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EntityTypes;

final class CatEarsLayer extends RenderLayer<LivingEntityRenderState, EntityModel<LivingEntityRenderState>> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("kittenaddons", "textures/entity/cat_ears.png");
    private static final Model<Unit> OUTER = new Model.Simple(bake(false), RenderTypes::entitySolid);
    private static final Model<Unit> INNER = new Model.Simple(bake(true), RenderTypes::entitySolid);
    private final RenderType renderType = RenderTypes.entitySolid(TEXTURE);

    private CatEarsLayer(RenderLayerParent<LivingEntityRenderState, EntityModel<LivingEntityRenderState>> parent) {
        super(parent);
    }

    @SuppressWarnings("unchecked") // This layer reads the animated head and never passes a state to the parent model.
    static void register() {
        LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
            var model = renderer.getModel();
            if (type == EntityTypes.ARMOR_STAND || !(model instanceof HumanoidModel<?> || model instanceof VillagerModel)) return;
            var parent = (RenderLayerParent<LivingEntityRenderState, EntityModel<LivingEntityRenderState>>) (RenderLayerParent<?, ?>) renderer;
            helper.register(new CatEarsLayer(parent));
        });
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, LivingEntityRenderState state, float yaw, float pitch) {
        var settings = KittenAddonsClient.config.catEars;
        if (!settings.enabled || settings.hideInvisible && state.isInvisible) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || state.distanceToCameraSq > settings.distance * settings.distance) return;
        if (state instanceof AvatarRenderState avatar) {
            if (avatar.id == mc.player.getId()) {
                var screen = mc.gui.screen();
                if (mc.options.getCameraType().isFirstPerson()
                        && !(screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen)) return;
            } else if (!settings.shows(CatEarsSettings.Target.NPC)
                    && (!settings.shows(CatEarsSettings.Target.PLAYER) || !listedPlayer(mc, avatar.id))) {
                return;
            }
        } else if (!settings.shows(CatEarsSettings.Target.HUMANOID)) {
            return;
        }

        EntityModel<?> model = getParentModel();
        if (!(model instanceof HeadedModel headed) || !headed.getHead().visible) return;
        boolean headgear = state.wornHeadType != null || !state.headItem.isEmpty()
                || state instanceof HumanoidRenderState humanoid && !humanoid.headEquipment.isEmpty();
        float height = headgear ? 0.61f : 0.52f;
        if (model instanceof VillagerModel) height += 0.13f;
        float scale = (float) settings.scale;

        pose.pushPose();
        model.root().translateAndRotate(pose);
        headed.translateToHead(pose);
        pose.translate(0, -height - (float) settings.heightOffset, 0);
        pose.scale(scale, scale, scale);
        collector.submitModel(OUTER, Unit.INSTANCE, pose, renderType, light, OverlayTexture.NO_OVERLAY,
                0xFF000000 | settings.colour, null, 0, null);
        collector.submitModel(INNER, Unit.INSTANCE, pose, renderType, light, OverlayTexture.NO_OVERLAY,
                0xFF000000 | settings.innerColour, null, 0, null);
        pose.popPose();
    }

    private static boolean listedPlayer(Minecraft mc, int id) {
        if (mc.level == null || mc.getConnection() == null) return false;
        var entity = mc.level.getEntity(id);
        if (entity == null || entity.getType() != EntityTypes.PLAYER) return false;
        var connection = mc.getConnection();
        var info = connection.getPlayerInfo(entity.getUUID());
        return info != null && connection.getListedOnlinePlayers().contains(info);
    }

    private static ModelPart bake(boolean inner) {
        var mesh = new MeshDefinition();
        for (int side = -1; side <= 1; side += 2) {
            var cubes = CubeListBuilder.create().texOffs(0, 0);
            if (inner) {
                cubes.addBox(-0.95f, -1.45f, -1.15f, 1.9f, 1.15f, 0.2f)
                        .addBox(-0.55f, -2.4f, -1.15f, 1.1f, 0.95f, 0.2f);
            } else {
                cubes.addBox(-1.55f, -1.35f, -1, 3.1f, 1.5f, 2)
                        .addBox(-1.1f, -2.55f, -1, 2.2f, 1.2f, 2)
                        .addBox(-0.55f, -3.45f, -0.8f, 1.1f, 0.9f, 1.6f);
            }
            mesh.getRoot().addOrReplaceChild(side < 0 ? "left" : "right", cubes,
                    PartPose.offsetAndRotation(side * 2.65f, 0, 0, 0, 0, side * 0.23f));
        }
        return LayerDefinition.create(mesh, 16, 16).bakeRoot();
    }
}
