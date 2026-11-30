package local.mcmod.rules.mixin;

import local.mcmod.rules.NestingRules;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Slot.class, remap = false)
abstract class SlotMixin {
    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void mcmod$mayPlace(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (!NestingRules.mayPlace((Slot) (Object) this, stack)) cir.setReturnValue(false);
    }

    @Inject(method = "safeInsert(Lnet/minecraft/world/item/ItemStack;I)Lnet/minecraft/world/item/ItemStack;",
        at = @At("HEAD"), cancellable = true)
    private void mcmod$safeInsert(ItemStack stack, int amount, CallbackInfoReturnable<ItemStack> cir) {
        if (!NestingRules.mayPlace((Slot) (Object) this, stack)) cir.setReturnValue(stack);
    }
}
