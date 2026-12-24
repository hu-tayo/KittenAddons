package dev.kittenaddons.mixin;

import dev.kittenaddons.RagnarockTracker;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class RagnarockDamageMixin {
    @Inject(method = "handleDamageEvent", at = @At("TAIL"))
    private void kittenAddons$ragnarockDamage(ClientboundDamageEventPacket packet, CallbackInfo ci) {
        RagnarockTracker.damage(packet.entityId());
    }

    @Inject(method = "handleSetHealth", at = @At("TAIL"))
    private void kittenAddons$ragnarockHealth(ClientboundSetHealthPacket packet, CallbackInfo ci) {
        RagnarockTracker.health(packet.getHealth());
    }

    @Inject(method = "setActionBarText", at = @At("TAIL"))
    private void kittenAddons$ragnarockActionBar(ClientboundSetActionBarTextPacket packet, CallbackInfo ci) {
        RagnarockTracker.actionBar(packet.text());
    }
}
