package local.mcmod.rules.mixin;

import local.mcmod.rules.NestingRules;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = InvWrapper.class, remap = false)
abstract class InvWrapperMixin {
    @Inject(method = "insertItem", at = @At("HEAD"), cancellable = true)
    private void mcmod$insert(int slot, ItemStack stack, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        if (!NestingRules.mayPlace(((InvWrapper) (Object) this).getInv(), slot, stack)) cir.setReturnValue(stack);
    }
}
