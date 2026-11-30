package local.mcmod.rules.mixin;

import com.eerussianguy.firmalife.common.blockentities.FoodShelfBlockEntity;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import local.mcmod.rules.ShelfFoodHandler;
import net.dries007.tfc.common.blockentities.InventoryBlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = InventoryBlockEntity.class, remap = false)
abstract class ShelfCapabilityMixin {
    @Unique private ShelfFoodHandler mcmod$shelfHandler;

    @ModifyReturnValue(method = "getSidedInventory", at = @At("RETURN"))
    private IItemHandler mcmod$shelfInventory(IItemHandler nativeHandler) {
        if (nativeHandler == null || !((Object)this instanceof FoodShelfBlockEntity shelf)) return nativeHandler;
        if (nativeHandler != shelf.getInventory()) return nativeHandler;
        if (mcmod$shelfHandler == null) mcmod$shelfHandler = new ShelfFoodHandler(shelf);
        return mcmod$shelfHandler;
    }
}
