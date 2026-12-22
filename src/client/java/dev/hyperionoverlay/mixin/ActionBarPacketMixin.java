package dev.hyperionoverlay.mixin;

import dev.hyperionoverlay.CastsHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientPacketListener.class, priority = 2000)
public abstract class ActionBarPacketMixin {
    @Inject(method = "setActionBarText", at = @At("HEAD"))
    private void hyperionOverlay$readActionBar(ClientboundSetActionBarTextPacket packet, CallbackInfo ci) {
        // Packet handlers can initially run on the network thread and then be replayed on the client thread.
        if (Minecraft.getInstance().packetProcessor().isSameThread()) {
            CastsHud.receive(packet.text());
        }
    }

    @Inject(method = "handleSystemChat", at = @At("HEAD"))
    private void hyperionOverlay$readSystemOverlay(ClientboundSystemChatPacket packet, CallbackInfo ci) {
        if (packet.overlay() && Minecraft.getInstance().packetProcessor().isSameThread()) {
            CastsHud.receive(packet.content());
        }
    }
}
