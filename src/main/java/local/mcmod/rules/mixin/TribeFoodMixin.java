package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "com.bobmowzie.mowziesmobs.server.inventory.InventoryUmvuthana", remap = false)
abstract class TribeFoodMixin {
    @ModifyExpressionValue(method = "reset", at = @At(value = "INVOKE", target =
        "Lcom/bobmowzie/mowziesmobs/server/entity/umvuthana/trade/Trade;getOutput()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack mcmod$sellFresh(ItemStack product) {
        return FoodCapability.has(product) ? FoodCapability.setCreatedNow(product) : product;
    }

    @ModifyReturnValue(method = "areItemsEqual", at = @At("RETURN"))
    private static boolean mcmod$acceptFreshFood(boolean original, ItemStack a, ItemStack b) {
        if (a.getItem() != b.getItem() || !FoodCapability.has(a)) return original;
        return !FoodCapability.isRotten(a);
    }
}
