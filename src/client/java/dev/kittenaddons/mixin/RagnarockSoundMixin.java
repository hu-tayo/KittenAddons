package dev.kittenaddons.mixin;

import dev.kittenaddons.RagnarockTracker;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SoundEngine.class)
public abstract class RagnarockSoundMixin {
    @Inject(method = "play", at = @At("HEAD"))
    private void kittenAddons$ragnarockSound(SoundInstance sound, CallbackInfoReturnable<SoundEngine.PlayResult> cir) {
        RagnarockTracker.sound(sound);
    }
}
