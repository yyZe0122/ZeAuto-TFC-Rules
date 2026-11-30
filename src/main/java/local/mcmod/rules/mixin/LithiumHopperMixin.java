package local.mcmod.rules.mixin;

import local.mcmod.rules.NestingRules;
import net.caffeinemc.mods.lithium.common.hopper.HopperHelper;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = HopperHelper.class, remap = false)
abstract class LithiumHopperMixin {
    @Inject(method = "tryMoveSingleItem(Lnet/minecraft/world/Container;Lnet/minecraft/world/WorldlyContainer;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;ILnet/minecraft/core/Direction;)Z",
        at = @At("HEAD"), cancellable = true)
    private static void mcmod$insert(Container target, WorldlyContainer sided, ItemStack stack,
                                    ItemStack checker, int slot, Direction face, CallbackInfoReturnable<Boolean> cir) {
        if (!NestingRules.mayPlace(target, slot, stack)) cir.setReturnValue(false);
    }
}
