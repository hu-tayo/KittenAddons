package dev.kittenaddons.mixin;

import dev.kittenaddons.RagnarockTracker;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class RagnarockUseMixin {
    // The first call consumes a fresh use click. The second repeats while the key is held.
    @Inject(method = "handleKeybinds", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Minecraft;startUseItem()V", ordinal = 0))
    private void kittenAddons$ragnarockUse(CallbackInfo ci) {
        RagnarockTracker.use((Minecraft) (Object) this);
    }
}
