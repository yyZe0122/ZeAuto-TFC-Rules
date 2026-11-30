package local.mcmod.rules.mixin;

import com.eerussianguy.firmalife.common.blockentities.OvenBottomBlockEntity;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.dries007.tfc.util.data.Fuel;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = OvenBottomBlockEntity.class, remap = false)
abstract class OvenFuelValidationMixin {
    @ModifyReturnValue(method = "isItemValid(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("RETURN"),
        require = 1, allow = 1)
    private boolean mcmod$requireFuelDefinition(boolean allowed, int slot, ItemStack stack) {
        return allowed && Fuel.get(stack) != null;
    }

    @WrapOperation(method = "consumeFuel()Z",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isEmpty()Z"), require = 1, allow = 1)
    private boolean mcmod$keepUnburnableStack(ItemStack stack, Operation<Boolean> original) {
        // The native empty-slot branch leaves the slot unchanged and returns the current burn state.
        return original.call(stack) || Fuel.get(stack) == null;
    }
}
