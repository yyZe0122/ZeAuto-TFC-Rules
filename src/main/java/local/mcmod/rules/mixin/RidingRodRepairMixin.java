package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import local.mcmod.rules.PackCraftingRecipes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RepairItemRecipe.class)
abstract class RidingRodRepairMixin {
    @ModifyReturnValue(method = "assemble(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;",
        at = @At("RETURN"))
    private ItemStack mcmod$keepFirstRod(ItemStack result, @Local(argsOnly = true) CraftingInput input) {
        if (!result.is(Items.CARROT_ON_A_STICK) && !result.is(Items.WARPED_FUNGUS_ON_A_STICK)) return result;
        for (var stack : input.items()) {
            if (stack.isEmpty()) continue;
            var rod = stack.get(PackCraftingRecipes.SOURCE_ROD.get());
            if (rod != null) result.set(PackCraftingRecipes.SOURCE_ROD.get(), rod);
            break;
        }
        return result;
    }
}
