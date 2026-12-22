package dev.hyperionoverlay.mixin;

import dev.hyperionoverlay.HitPreview;
import dev.hyperionoverlay.HyperionOverlayClient;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelExtractor.class)
public abstract class LevelExtractorMixin {
    @Inject(method = "extractEntity", at = @At("RETURN"))
    private void hyperionOverlay$outlineHit(Entity entity, float partialTick,
            CallbackInfoReturnable<EntityRenderState> cir) {
        // Vanilla consumes the extracted color in its entity outline pass.
        if (HitPreview.shouldOutline(entity)) {
            cir.getReturnValue().outlineColor = 0xFF000000 | HyperionOverlayClient.config.hitOutlineColor;
        }
    }
}
