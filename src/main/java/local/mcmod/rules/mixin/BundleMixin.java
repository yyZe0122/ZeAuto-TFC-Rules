package local.mcmod.rules.mixin;

import local.mcmod.rules.NestingRules;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BundleContents.Mutable.class, remap = false)
abstract class BundleMixin {
    // Both direct insertion and Slot.safeTake consult this limit before removing source items.
    @Inject(method = "getMaxAmountToAdd", at = @At("HEAD"), cancellable = true)
    private void mcmod$capacity(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (NestingRules.blocksStorageInsertion(stack)) cir.setReturnValue(0);
    }
}
