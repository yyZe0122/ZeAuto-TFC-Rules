package local.mcmod.rules.mixin;

import local.mcmod.rules.NestingRules;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ItemStack.class, remap = false)
abstract class ItemStackMixin {
    // Empty vessels/bundles may be stored, but cannot be filled in place inside another container.
    @Inject(method = "overrideStackedOnOther", at = @At("HEAD"), cancellable = true)
    private void mcmod$carriedClick(Slot slot, ClickAction action, Player player, CallbackInfoReturnable<Boolean> cir) {
        if (!NestingRules.allowsPlayerOrCrafting(slot.container) && NestingRules.isPortableStorage(slot.getItem()))
            cir.setReturnValue(false);
    }

    @Inject(method = "overrideOtherStackedOnMe", at = @At("HEAD"), cancellable = true)
    private void mcmod$slotClick(ItemStack carried, Slot slot, ClickAction action, Player player,
                                SlotAccess access, CallbackInfoReturnable<Boolean> cir) {
        if (!NestingRules.allowsPlayerOrCrafting(slot.container) && NestingRules.isPortableStorage(slot.getItem()))
            cir.setReturnValue(false);
    }
}
