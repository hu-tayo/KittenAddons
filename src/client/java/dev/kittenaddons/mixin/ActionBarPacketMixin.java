package dev.kittenaddons.mixin;

import dev.kittenaddons.CastsHud;
import dev.kittenaddons.CombatTracker;
import dev.kittenaddons.MenuAutoCloseTracker;
import dev.kittenaddons.RagnarockTracker;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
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
    @Inject(method = "handleContainerSetSlot", at = @At("RETURN"))
    private void kittenAddons$serverSlot(ClientboundContainerSetSlotPacket packet, CallbackInfo ci) {
        MenuAutoCloseTracker.serverSlot(packet.getContainerId(), packet.getSlot(), packet.getItem());
    }

    @Inject(method = "handleContainerContent", at = @At("RETURN"))
    private void kittenAddons$serverContents(ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
        MenuAutoCloseTracker.serverContents(packet.containerId(), packet.items());
    }

    @Inject(method = "setActionBarText", at = @At("HEAD"))
    private void kittenAddons$readActionBar(ClientboundSetActionBarTextPacket packet, CallbackInfo ci) {
        // Packet handlers can initially run on the network thread and then be replayed on the client thread.
        if (Minecraft.getInstance().packetProcessor().isSameThread()) {
            CastsHud.receive(packet.text());
            CombatTracker.actionBar(packet.text());
            RagnarockTracker.actionBar(packet.text());
        }
    }

    @Inject(method = "handleSystemChat", at = @At("HEAD"))
    private void kittenAddons$readSystemOverlay(ClientboundSystemChatPacket packet, CallbackInfo ci) {
        if (packet.overlay() && Minecraft.getInstance().packetProcessor().isSameThread()) {
            CastsHud.receive(packet.content());
            CombatTracker.actionBar(packet.content());
            RagnarockTracker.actionBar(packet.content());
        }
    }
}
