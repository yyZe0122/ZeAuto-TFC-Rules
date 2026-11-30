package local.mcmod.rules.mixin;

import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.p3pp3rf1y.sophisticatedcore.common.gui.StorageContainerMenuBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = StorageContainerMenuBase.class, remap = false)
abstract class StorageMenuMixin {
    // Empty-slot quick transfers must respect per-item stack limits (e.g. tools, vessels and TFC food).
    @Redirect(method = "mergeItemStack(Lnet/minecraft/world/item/ItemStack;IIZZZ)Lnet/minecraft/world/item/ItemStack;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;getMaxStackSize()I"))
    private int mcmod$slotLimitForItem(Slot slot, ItemStack stack, int startIndex, int endIndex,
            boolean reverseDirection, boolean transferMaxStackSize, boolean allowOverflow) {
        return slot.getMaxStackSize(stack);
    }
}
