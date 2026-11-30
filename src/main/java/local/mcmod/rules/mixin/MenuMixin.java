package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import local.mcmod.rules.NestingRules;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = AbstractContainerMenu.class, remap = false)
abstract class MenuMixin {
    @WrapOperation(method = {"doClick", "moveItemStackTo"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/inventory/Slot;mayPlace(Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean mcmod$placement(Slot slot, ItemStack stack, Operation<Boolean> original) {
        return NestingRules.mayPlace(slot, stack) && original.call(slot, stack);
    }

    // Vanilla's merge-into-existing-stack branch does not call Slot.mayPlace.
    @WrapOperation(method = "moveItemStackTo", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;isSameItemSameComponents(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean mcmod$merge(ItemStack incoming, ItemStack existing, Operation<Boolean> original, @Local Slot slot) {
        return NestingRules.mayPlace(slot, incoming) && original.call(incoming, existing);
    }
}
