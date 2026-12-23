package dev.hyperionoverlay.mixin;

import dev.hyperionoverlay.RngMeterTracker;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
    // In 26.2 both client-added and server system messages reach this overload.
    @Inject(method = "addMessage", at = @At("RETURN"))
    private void hyperionOverlay$readDisplayedChat(Component message, MessageSignature signature,
            GuiMessageSource source, GuiMessageTag tag, CallbackInfo ci) {
        RngMeterTracker.receiveDisplayed(message);
    }
}
