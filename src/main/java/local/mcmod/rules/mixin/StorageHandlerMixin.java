package local.mcmod.rules.mixin;

import local.mcmod.rules.NestingRules;
import net.dries007.tfc.common.capabilities.InventoryWrapper;
import net.dries007.tfc.common.component.mold.Vessel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = {SidedInvWrapper.class, InventoryWrapper.class, Vessel.class}, remap = false)
abstract class StorageHandlerMixin {
    @Inject(method = "insertItem", at = @At("HEAD"), cancellable = true)
    private void mcmod$insert(int slot, ItemStack stack, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        if (NestingRules.blocksStorageInsertion(stack)) cir.setReturnValue(stack);
    }
}
