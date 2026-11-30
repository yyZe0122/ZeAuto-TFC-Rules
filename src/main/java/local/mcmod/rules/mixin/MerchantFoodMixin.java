package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MerchantOffer.class)
abstract class MerchantFoodMixin {
    @ModifyReturnValue(method = "satisfiedBy", at = @At("RETURN"))
    private boolean mcmod$buyFresh(boolean accepted, ItemStack first, ItemStack second) {
        return accepted && !FoodCapability.isRotten(first) && !FoodCapability.isRotten(second);
    }

    @ModifyReturnValue(method = "assemble", at = @At("RETURN"))
    private ItemStack mcmod$sellFresh(ItemStack product) {
        return FoodCapability.has(product) ? FoodCapability.setCreatedNow(product) : product;
    }
}
