package local.mcmod.rules.mixin;

import com.eerussianguy.firmalife.common.blockentities.MixingBowlBlockEntity;
import com.eerussianguy.firmalife.common.blockentities.MixingBowlBlockEntity.MixingBowlInventory;
import com.eerussianguy.firmalife.common.recipes.MixingBowlRecipe;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.ArrayList;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = MixingBowlBlockEntity.class, priority = 1100, remap = false)
abstract class MixingBowlFoodMixin {
    @WrapOperation(method = "finishMixing()V", at = @At(value = "INVOKE", target =
        "Lcom/eerussianguy/firmalife/common/recipes/MixingBowlRecipe;assemble("
            + "Lcom/eerussianguy/firmalife/common/blockentities/MixingBowlBlockEntity$MixingBowlInventory;"
            + "Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;"),
        require = 1, allow = 1)
    private ItemStack mcmod$inheritFood(MixingBowlRecipe recipe, MixingBowlInventory inventory,
            HolderLookup.Provider registries, Operation<ItemStack> original) {
        ItemStack output = original.call(recipe, inventory, registries);
        if (!FoodCapability.has(output)) return output;
        var inputs = new ArrayList<ItemStack>();
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (FoodCapability.has(stack)) inputs.add(stack);
        }
        if (inputs.isEmpty()) return output;
        return inputs.size() == 1 ? FoodCapability.updateFoodFromPrevious(inputs.getFirst(), output.copy())
            : FoodCapability.updateFoodFromAllPrevious(inputs, output.copy());
    }
}
