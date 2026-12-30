package dev.kittenaddons.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MultiPlayerGameMode.class)
public interface GameModeSlotAccessor {
    @Invoker("ensureHasSentCarriedItem")
    void kittenAddons$syncSelectedSlot();
}
