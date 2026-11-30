package local.mcmod.rules.mixin;

import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlockEntity;
import local.mcmod.rules.NestingRules;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ItemStackHandler.class, remap = false)
abstract class ItemHandlerMixin {
    @Inject(method = "insertItem", at = @At("HEAD"), cancellable = true)
    private void mcmod$insert(int slot, ItemStack stack, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        if (!((Object) this instanceof MechanicalCrafterBlockEntity.Inventory)
                && NestingRules.blocksStorageInsertion((ItemStackHandler) (Object) this, slot, stack)) cir.setReturnValue(stack);
    }
}
