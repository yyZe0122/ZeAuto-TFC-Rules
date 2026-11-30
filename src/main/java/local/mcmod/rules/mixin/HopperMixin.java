package local.mcmod.rules.mixin;

import local.mcmod.rules.NestingRules;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = HopperBlockEntity.class, remap = false)
abstract class HopperMixin {
    @Inject(method = "canPlaceItemInContainer", at = @At("HEAD"), cancellable = true)
    private static void mcmod$insert(Container target, ItemStack stack, int slot, Direction face,
                                      CallbackInfoReturnable<Boolean> cir) {
        if (!NestingRules.mayPlace(target, slot, stack)) cir.setReturnValue(false);
    }
}
