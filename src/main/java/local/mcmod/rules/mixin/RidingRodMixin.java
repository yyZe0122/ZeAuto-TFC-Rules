package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import local.mcmod.rules.PackCraftingRecipes;
import net.minecraft.world.item.FoodOnAStickItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FoodOnAStickItem.class)
abstract class RidingRodMixin {
    @ModifyExpressionValue(method = "use", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/world/item/ItemStack;hurtAndConvertOnBreak(ILnet/minecraft/world/level/ItemLike;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack mcmod$returnCopperRod(ItemStack result) {
        if (!result.is(Items.FISHING_ROD)) return result;
        var source = result.getOrDefault(PackCraftingRecipes.SOURCE_ROD.get(), ItemContainerContents.EMPTY).copyOne();
        return source.isEmpty() ? result.transmuteCopy(PackCraftingRecipes.copperRod()) : source;
    }
}
