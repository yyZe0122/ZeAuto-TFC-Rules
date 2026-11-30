package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import java.util.ArrayList;
import java.util.List;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BasinRecipe.class, priority = 1100, remap = false)
abstract class BasinFoodMixin {
    @Unique private static final String mcmod$apply = "apply(Lcom/simibubi/create/content/processing/basin/BasinBlockEntity;"
        + "Lnet/minecraft/world/item/crafting/Recipe;Z)Z";

    // Create allocates its slot counts at the start of each simulated or real pass.
    @Inject(method = mcmod$apply, at = @At(value = "INVOKE", ordinal = 0, target =
        "Lnet/neoforged/neoforge/items/IItemHandler;getSlots()I"), require = 1, allow = 1)
    private static void mcmod$beginFoodPass(CallbackInfoReturnable<Boolean> cir,
            @Share("foodInputs") LocalRef<List<ItemStack>> foodInputs) {
        foodInputs.set(new ArrayList<>());
    }

    @WrapOperation(method = mcmod$apply, at = @At(value = "INVOKE", target =
        "Lnet/minecraft/world/item/crafting/Ingredient;test(Lnet/minecraft/world/item/ItemStack;)Z"), require = 1, allow = 1)
    private static boolean mcmod$rememberFood(Ingredient ingredient, ItemStack candidate, Operation<Boolean> original,
            @Share("foodInputs") LocalRef<List<ItemStack>> foodInputs) {
        boolean matched = original.call(ingredient, candidate);
        if (matched && FoodCapability.has(candidate)) foodInputs.get().add(candidate.copy());
        return matched;
    }

    @ModifyExpressionValue(method = mcmod$apply, at = @At(value = "INVOKE", target =
        "Lcom/simibubi/create/content/processing/basin/BasinRecipe;rollResults(Lnet/minecraft/util/RandomSource;)Ljava/util/List;"),
        require = 1, allow = 1)
    private static List<ItemStack> mcmod$rolledFood(List<ItemStack> outputs,
            @Share("foodInputs") LocalRef<List<ItemStack>> foodInputs) {
        var inputs = foodInputs.get();
        if (inputs.isEmpty() || outputs.stream().noneMatch(FoodCapability::has)) return outputs;
        var results = new ArrayList<ItemStack>(outputs.size());
        for (ItemStack output : outputs) results.add(mcmod$inheritFood(output, inputs));
        return results;
    }

    @ModifyExpressionValue(method = mcmod$apply, at = @At(value = "INVOKE", target =
        "Lnet/minecraft/world/item/crafting/Recipe;getResultItem(Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;"),
        require = 1, allow = 1)
    private static ItemStack mcmod$recipeFood(ItemStack output,
            @Share("foodInputs") LocalRef<List<ItemStack>> foodInputs) {
        return mcmod$inheritFood(output, foodInputs.get());
    }

    @Unique
    private static ItemStack mcmod$inheritFood(ItemStack output, List<ItemStack> inputs) {
        if (inputs.isEmpty() || !FoodCapability.has(output)) return output;
        return inputs.size() == 1 ? FoodCapability.updateFoodFromPrevious(inputs.getFirst(), output.copy())
            : FoodCapability.updateFoodFromAllPrevious(inputs, output.copy());
    }
}
