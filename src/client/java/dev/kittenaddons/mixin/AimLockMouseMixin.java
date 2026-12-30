package dev.kittenaddons.mixin;

import dev.kittenaddons.AimLock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class AimLockMouseMixin {
    @Inject(method = "turnPlayer", at = @At("RETURN"))
    private void kittenAddons$maintainAim(double elapsed, CallbackInfo ci) {
        AimLock.apply(Minecraft.getInstance());
    }
}
