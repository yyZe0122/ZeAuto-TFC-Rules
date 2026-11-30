package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import local.mcmod.rules.client.SurvivalView;
import net.minecraft.client.gui.screens.recipebook.RecipeCollection;
import net.minecraft.stats.RecipeBook;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RecipeCollection.class)
abstract class SurvivalRecipeBookMixin {
    @WrapOperation(method = {"updateKnownRecipes", "canCraft"}, at = @At(value = "INVOKE", target =
        "Lnet/minecraft/stats/RecipeBook;contains(Lnet/minecraft/world/item/crafting/RecipeHolder;)Z"))
    private boolean mcmod$available(RecipeBook book, RecipeHolder<?> holder, Operation<Boolean> original) {
        return original.call(book, holder) && !SurvivalView.unavailableRecipe(holder.value());
    }
}
