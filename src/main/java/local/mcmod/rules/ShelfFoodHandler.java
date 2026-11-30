package local.mcmod.rules;

import com.eerussianguy.firmalife.common.blockentities.FoodShelfBlockEntity;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

/** Exposed inventory view for a Firmalife shelf or hanger. Only the stored portion carries its shelf trait. */
public final class ShelfFoodHandler implements IItemHandlerModifiable {
    private final FoodShelfBlockEntity shelf;

    public ShelfFoodHandler(FoodShelfBlockEntity shelf) {
        this.shelf = shelf;
    }

    private ItemStack unpack(ItemStack stored) {
        ItemStack copy = stored.copy();
        for (var trait : shelf.getPossibleTraits()) FoodCapability.removeTrait(copy, trait);
        return copy;
    }

    private ItemStack applyStorageTrait(ItemStack copy) {
        if (shelf.isClimateValid()) FoodCapability.applyTrait(copy, shelf.getFoodTrait());
        return copy;
    }

    @Override public int getSlots() { return shelf.getInventory().getSlots(); }
    @Override public int getSlotLimit(int slot) { return shelf.getInventory().getSlotLimit(slot); }
    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return !NestingRules.blocksStorageInsertion(stack) && shelf.isItemValid(slot, stack);
    }
    @Override public ItemStack getStackInSlot(int slot) { return unpack(shelf.getInventory().getStackInSlot(slot)); }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        shelf.getInventory().setStackInSlot(slot, applyStorageTrait(stack.copy()));
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return unpack(shelf.getInventory().extractItem(slot, amount, simulate));
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !isItemValid(slot, stack)) return stack;
        ItemStack stored = shelf.getInventory().getStackInSlot(slot);
        int space = Math.min(stack.getMaxStackSize(), getSlotLimit(slot)) - stored.getCount();
        int offered = Math.min(stack.getCount(), space);
        if (offered <= 0) return stack;
        ItemStack portion = applyStorageTrait(stack.copyWithCount(offered));
        ItemStack merged = FoodCapability.mergeItemStacks(stored.copy(), portion);
        int accepted = offered - portion.getCount();
        if (accepted == 0) return stack;
        if (!simulate) shelf.getInventory().setStackInSlot(slot, merged);
        return stack.copyWithCount(stack.getCount() - accepted);
    }
}
