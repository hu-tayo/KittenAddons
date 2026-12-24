package dev.kittenaddons.mixin;

import dev.kittenaddons.KittenAddonsClient;
import dev.kittenaddons.OverlayConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Camera.class)
public abstract class CameraFovMixin {
    @ModifyArg(method = "tickFov", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/AbstractClientPlayer;getFieldOfViewModifier(ZF)F"), index = 1)
    private float kittenaddons$dynamicStrength(float vanillaStrength) {
        var config = KittenAddonsClient.config;
        return config.fovModuleEnabled ? (config.ignoreDynamicFov ? 0 : config.dynamicFovStrength / 100.0f) : vanillaStrength;
    }

    @ModifyVariable(method = "calculateFov", at = @At(value = "STORE"), index = 2)
    private float kittenaddons$worldFov(float vanillaFov) {
        var config = KittenAddonsClient.config;
        if (!config.fovModuleEnabled) return vanillaFov;
        float base = OverlayConfig.clampFov(config.customFov);
        float vanillaBase = Minecraft.getInstance().options.fov().get();
        float result = config.ignoreDynamicFov ? base : base * vanillaFov / vanillaBase;
        return Math.clamp(result, 1.0f, 179.0f);
    }
}

