package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.chauvedev.woodencog.compat.jei.HeatedBasinCategory;
import net.chauvedev.woodencog.recipes.heatedRecipes.recipes.HeatedBasinRecipe;
import net.dries007.tfc.config.ItemTemperatureDisplayStyle;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = HeatedBasinCategory.class, remap = false)
abstract class HeatedBasinLabelMixin {
    @ModifyArg(method = "draw(Lnet/minecraft/world/item/crafting/RecipeHolder;Lmezz/jei/api/gui/ingredient/IRecipeSlotsView;Lnet/minecraft/client/gui/GuiGraphics;DD)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I"),
            index = 1, require = 1, allow = 1)
    private String mcmod$heatLabel(String original, @Local(argsOnly = true) RecipeHolder<? extends HeatedBasinRecipe> recipe) {
        // WoodenCog draws this label only for positive heat and already supplies the native text color.
        int temperature = recipe.value().getRequiredHeat().getTemperature();
        return ItemTemperatureDisplayStyle.COLOR.formatColored(temperature).getString();
    }
}
