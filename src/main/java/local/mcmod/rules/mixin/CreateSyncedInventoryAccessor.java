package local.mcmod.rules.mixin;

import com.simibubi.create.foundation.blockEntity.SyncedBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "com.simibubi.create.foundation.item.SmartInventory$SyncedStackHandler", remap = false)
public interface CreateSyncedInventoryAccessor {
    @Accessor("blockEntity") SyncedBlockEntity mcmod$inventoryOwner();
}
