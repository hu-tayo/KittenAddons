package dev.kittenaddons.mixin;

import dev.kittenaddons.LividSprayTracker;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientCommonPacketListenerImpl.class)
public abstract class LividServerTickMixin {
    // Hypixel's negative-ID ping packets are the server tick signal documented by Devonian.
    // RETURN runs after vanilla has handled the packet on the client thread.
    @Inject(method = "handlePing", at = @At("RETURN"))
    private void kittenAddons$lividTick(ClientboundPingPacket packet, CallbackInfo ci) {
        if (packet.getId() < 0 && (Object) this instanceof ClientPacketListener)
            LividSprayTracker.serverTick();
    }
}
