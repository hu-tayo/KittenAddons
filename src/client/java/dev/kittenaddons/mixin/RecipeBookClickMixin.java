package dev.kittenaddons.mixin;

import dev.kittenaddons.ClickOutside;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractRecipeBookScreen.class)
public abstract class RecipeBookClickMixin {
    @Inject(method = "mouseClicked", at = @At("HEAD"))
    private void kittenAddons$beforeClick(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        var recipe = ((RecipeBookAccessor) this).kittenAddons$recipeBook();
        var search = ((RecipeBookSearchAccessor) recipe).kittenAddons$searchBox();
        ClickOutside.recipeSearchFocused = recipe.isVisible() && search != null && search.isFocused();
    }

    @Inject(method = "mouseClicked", at = @At("RETURN"))
    private void kittenAddons$afterClick(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        ClickOutside.recipeSearchFocused = false;
    }
}
