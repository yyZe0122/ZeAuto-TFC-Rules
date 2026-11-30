package local.mcmod.rules.mixin;

import com.github.ysbbbbbb.kaleidoscopecookery.blockentity.kitchen.PotBlockEntity;
import com.github.ysbbbbbb.kaleidoscopecookery.blockentity.kitchen.StockpotBlockEntity;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = {PotBlockEntity.class, StockpotBlockEntity.class}, remap = false)
abstract class CookeryDishMixin {
    @Shadow(remap = false) private NonNullList<ItemStack> inputs;
    @Shadow(remap = false) private ItemStack result;

    @Inject(method = {"applyRecipe", "applyFlexRecipe"}, at = {
        @At(value = "FIELD", target = "Lcom/github/ysbbbbbb/kaleidoscopecookery/blockentity/kitchen/PotBlockEntity;result:Lnet/minecraft/world/item/ItemStack;",
            opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER),
        @At(value = "FIELD", target = "Lcom/github/ysbbbbbb/kaleidoscopecookery/blockentity/kitchen/StockpotBlockEntity;result:Lnet/minecraft/world/item/ItemStack;",
            opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER)
    }, require = 2)
    private void mcmod$ageRecipeDish(CallbackInfo ci) {
        FoodCapability.updateFoodFromAllPrevious(inputs, result);
    }
}
