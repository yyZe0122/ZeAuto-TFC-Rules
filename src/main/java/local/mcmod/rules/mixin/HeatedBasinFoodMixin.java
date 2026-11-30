package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.chauvedev.woodencog.recipes.heatedRecipes.recipes.HeatedBasinRecipe;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = HeatedBasinRecipe.class, remap = false)
abstract class HeatedBasinFoodMixin {
    @ModifyExpressionValue(method = "apply(Lcom/simibubi/create/content/processing/basin/BasinBlockEntity;"
            + "Lnet/minecraft/world/item/crafting/Recipe;Z)Z",
        at = @At(value = "INVOKE", target = "Lnet/chauvedev/woodencog/recipes/heatedRecipes/recipes/HeatedBasinRecipe;"
            + "rollResults(Ljava/util/List;Lnet/minecraft/util/RandomSource;)Ljava/util/List;"),
        require = 2, allow = 2)
    private static List<ItemStack> mcmod$inheritFood(List<ItemStack> outputs,
            @Local(index = 4) IItemHandler inventory, @Local(index = 14) int[] consumedCounts) {
        if (outputs.stream().noneMatch(FoodCapability::has)) return outputs;
        // Both roll branches run before real extraction, with the completed item allotment.
        var inputs = new ArrayList<ItemStack>();
        for (int slot = 0; slot < consumedCounts.length; slot++) {
            int count = consumedCounts[slot];
            if (count == 0) continue;
            ItemStack stack = inventory.getStackInSlot(slot);
            if (FoodCapability.has(stack)) inputs.addAll(Collections.nCopies(count, stack));
        }
        if (inputs.isEmpty()) return outputs;
        var results = new ArrayList<ItemStack>(outputs.size());
        for (ItemStack output : outputs) {
            if (!FoodCapability.has(output)) results.add(output);
            else if (inputs.size() == 1) results.add(FoodCapability.updateFoodFromPrevious(inputs.getFirst(), output.copy()));
            else results.add(FoodCapability.updateFoodFromAllPrevious(inputs, output.copy()));
        }
        return results;
    }
}
