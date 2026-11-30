package local.mcmod.rules.mixin;

import com.simibubi.create.foundation.blockEntity.ItemHandlerContainer;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ItemHandlerContainer.class, remap = false)
public interface CreateInventoryAccessor {
    @Accessor("inv") IItemHandlerModifiable mcmod$wrappedInventory();
}
