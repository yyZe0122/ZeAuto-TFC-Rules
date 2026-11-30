package local.mcmod.rules;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.ForwardingItemHandler;

/** Checks one block's drops without modifying the destination inventory. */
public final class QuarryOutputSpace extends ForwardingItemHandler {
    private final Int2ObjectOpenHashMap<ItemStack> reserved = new Int2ObjectOpenHashMap<>();

    private QuarryOutputSpace(IItemHandler output) {
        super(output);
    }

    public static boolean canFit(IItemHandler output, List<ItemStack> drops) {
        if (drops.size() == 1) {
            return ItemHandlerHelper.insertItemStacked(output, drops.getFirst().copy(), true).isEmpty();
        }
        var plan = new QuarryOutputSpace(output);
        for (ItemStack drop : drops) {
            if (!ItemHandlerHelper.insertItemStacked(plan, drop, false).isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        ItemStack planned = reserved.get(slot);
        return planned == null ? super.getStackInSlot(slot) : planned;
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        ItemStack existing = super.getStackInSlot(slot);
        ItemStack planned = reserved.getOrDefault(slot, existing);
        if (!planned.isEmpty() && !ItemStack.isSameItemSameComponents(planned, stack)) return stack;

        // Probe the real handler for all drops sharing this slot so that its filters and limits still apply.
        int alreadyReserved = planned.getCount() - existing.getCount();
        int requested = (int) Math.min(Integer.MAX_VALUE, (long) alreadyReserved + stack.getCount());
        ItemStack remainder = super.insertItem(slot, stack.copyWithCount(requested), true);
        int accepted = Math.min(stack.getCount(), requested - remainder.getCount() - alreadyReserved);
        if (accepted <= 0) return stack;
        if (!simulate) reserved.put(slot, stack.copyWithCount(planned.getCount() + accepted));
        return stack.copyWithCount(stack.getCount() - accepted);
    }
}
