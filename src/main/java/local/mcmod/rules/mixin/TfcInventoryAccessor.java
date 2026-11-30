package local.mcmod.rules.mixin;

import net.dries007.tfc.common.capabilities.InventoryItemHandler;
import net.dries007.tfc.common.container.ISlotCallback;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = InventoryItemHandler.class, remap = false)
public interface TfcInventoryAccessor {
    @Accessor("callback") ISlotCallback mcmod$slotOwner();
}
