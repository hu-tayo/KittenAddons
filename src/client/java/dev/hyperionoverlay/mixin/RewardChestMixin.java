package dev.hyperionoverlay.mixin;

import dev.hyperionoverlay.RngMeterTracker;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.gui.GuiGraphicsExtractor;

@Mixin(AbstractContainerScreen.class)
public abstract class RewardChestMixin {
    @Inject(method = "slotClicked", at = @At("HEAD"))
    private void hyperionOverlay$chestClick(Slot slot, int slotId, int button, ContainerInput input, CallbackInfo ci) {
        RngMeterTracker.chestClick((AbstractContainerScreen<?>) (Object) this, slot, slotId);
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void hyperionOverlay$drawTitle(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        RngMeterTracker.drawDropTitle(graphics);
    }
}
