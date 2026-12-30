package dev.kittenaddons.mixin;

import dev.kittenaddons.ClickOutside;
import dev.kittenaddons.MenuAutoCloseTracker;
import dev.kittenaddons.KittenAddonsClient;
import dev.kittenaddons.OverlayConfig;
import dev.kittenaddons.ServerAddress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
public abstract class ClickOutsideMixin extends Screen {
    private static final Logger kittenAddons$logger = LoggerFactory.getLogger("kittenaddons");
    @Shadow protected int leftPos;
    @Shadow protected int topPos;
    @Shadow protected int imageWidth;
    @Shadow protected int imageHeight;
    @Shadow protected abstract boolean hasClickedOutside(double x, double y, int left, int top);
    @Shadow public abstract AbstractContainerMenu getMenu();

    protected ClickOutsideMixin(Component title) { super(title); }

    @Inject(method = "init", at = @At("RETURN"))
    private void kittenAddons$opened(CallbackInfo ci) {
        var c = KittenAddonsClient.config;
        if (c.visualQolModuleEnabled && c.clickOutsideDebug) {
            String title = ClickOutside.strip(getTitle().getString());
            kittenAddons$logger.info("[ClickOutside] Opened: {} (excluded: {})", title,
                    ClickOutside.excluded(title, c.clickOutsideExclusions) ? "yes" : "no");
        }
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void kittenAddons$click(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        var c = KittenAddonsClient.config;
        var screen = (AbstractContainerScreen<?>) (Object) this;
        if (ClickOutside.recipeSearchFocused || !c.visualQolModuleEnabled || !c.clickOutsideToClose || screen instanceof CreativeModeInventoryScreen) return;
        int button = event.button();
        if (button != 0 && button != 1 || button == 0 && c.clickOutsideButton == OverlayConfig.ClickOutsideButton.RIGHT
                || button == 1 && c.clickOutsideButton == OverlayConfig.ClickOutsideButton.LEFT) return;
        var server = Minecraft.getInstance().getCurrentServer();
        if (c.clickOutsideHypixelAndChestsOnly && !(getMenu() instanceof ChestMenu)
                && (server == null || !ServerAddress.isHypixel(server.ip))) return;
        if (ClickOutside.excluded(getTitle().getString(), c.clickOutsideExclusions)) return;
        if (!ClickOutside.shouldClose(ClickOutside.outsideBounds(event.x(), event.y(), leftPos, topPos, imageWidth, imageHeight)
                && hasClickedOutside(event.x(), event.y(), leftPos, topPos), !getMenu().getCarried().isEmpty())) return;
        if (screen instanceof RecipeBookAccessor accessor) {
            var recipe = accessor.kittenAddons$recipeBook();
            var search = ((RecipeBookSearchAccessor) recipe).kittenAddons$searchBox();
            if (recipe.isVisible() && search != null && search.isFocused()) return;
        }
        for (var child : children()) if (kittenAddons$protected(child, event.x(), event.y())) return;
        onClose();
        cir.setReturnValue(true);
    }

    @Inject(method = "slotClicked", at = @At("HEAD"))
    private void kittenAddons$slotClicked(Slot slot, int slotId, int button, ContainerInput input, CallbackInfo ci) {
        MenuAutoCloseTracker.clicked((AbstractContainerScreen<?>) (Object) this, slot, button, input);
    }

    private static boolean kittenAddons$protected(GuiEventListener child, double x, double y) {
        if (child instanceof AbstractWidget widget && !widget.visible) return false;
        if (child instanceof EditBox box && box.isFocused()) return true;
        if (child.isMouseOver(x, y)) return true;
        if (child instanceof ContainerEventHandler container)
            for (var nested : container.children()) if (kittenAddons$protected(nested, x, y)) return true;
        return false;
    }
}
