package local.mcmod.rules.mixin;

import local.mcmod.rules.NestingRules;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.p3pp3rf1y.sophisticatedcore.inventory.InventoryHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = InventoryHandler.class, remap = false)
abstract class BackpackHandlerMixin extends ItemStackHandler {
    @Inject(method = "getBaseStackLimit(Lnet/minecraft/world/item/ItemStack;)I", at = @At("HEAD"), cancellable = true)
    private void mcmod$protectStackSize(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (stack.isEmpty()) return; // The native empty-stack query describes the slot itself.
        int limit = stack.getMaxStackSize();
        if (limit <= 1 || FoodCapability.has(stack) || NestingRules.isPortableStorage(stack)) cir.setReturnValue(limit);
    }

    @Inject(method = "isItemValid(ILnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;)Z",
        at = @At("HEAD"), cancellable = true)
    private void mcmod$mayPlace(int slot, ItemStack stack, Player player, CallbackInfoReturnable<Boolean> cir) {
        if (NestingRules.blocksStorageInsertion(this, slot, stack)) cir.setReturnValue(false);
    }

    @Inject(method = {"insertItem(ILnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/item/ItemStack;", "insertItemOnlyToSlot"},
        at = @At("HEAD"), cancellable = true)
    private void mcmod$insert(int slot, ItemStack stack, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        if (NestingRules.blocksStorageInsertion(this, slot, stack)) cir.setReturnValue(stack);
    }

    @Inject(method = "insertItem(Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/item/ItemStack;",
        at = @At("HEAD"), cancellable = true)
    private void mcmod$insertAny(ItemStack stack, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        if (NestingRules.blocksStorageInsertion(this, -1, stack)) cir.setReturnValue(stack);
    }
}
