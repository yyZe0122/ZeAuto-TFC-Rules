package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.blay09.mods.inventoryessentials.ServerInventoryTransfers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ServerInventoryTransfers.class, remap = false)
abstract class InventoryEssentialsTransferMixin {
    @WrapOperation(method = "singleTransfer", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerPlayer;addItem(Lnet/minecraft/world/item/ItemStack;)Z"))
    private static boolean mcmod$returnRemainderToSlot(ServerPlayer player, ItemStack remainder,
            Operation<Boolean> original, @Local(argsOnly = true) Slot slot) {
        ItemStack current = slot.getItem();
        int total = current.getCount() + remainder.getCount();
        if (!current.isEmpty() && ItemStack.isSameItemSameComponents(current, remainder)
                && total <= Math.min(current.getMaxStackSize(), slot.getMaxStackSize(current))) {
            int before = current.getCount();
            slot.set(current.copyWithCount(total));
            ItemStack after = slot.getItem();
            boolean sameStack = ItemStack.isSameItemSameComponents(after, current);
            if (sameStack && after.getCount() >= total) return true;
            if (sameStack && after.getCount() > before) {
                remainder.shrink(after.getCount() - before);
            }
            if (remainder.isEmpty()) return true;
        }
        return original.call(player, remainder);
    }
}
