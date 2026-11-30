package local.mcmod.rules;

import javax.annotation.Nullable;
import net.dries007.tfc.common.container.BlockEntityContainer;
import net.dries007.tfc.common.container.ButtonHandlerContainer;
import net.dries007.tfc.common.container.ISlotCallback;
import net.dries007.tfc.common.container.slot.CallbackSlot;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

public final class MetalFoodVesselMenu extends BlockEntityContainer<MetalFoodVesselBlockEntity>
        implements ButtonHandlerContainer {
    public static final int SEAL_BUTTON = 0;
    public static final int PLAYER_INVENTORY_OFFSET = 24;

    private final int columns;

    static MetalFoodVesselMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf data) {
        var pos = data.readBlockPos();
        var block = data.readBoolean() ? MetalFoodVesselBlock.STEEL.get() : MetalFoodVesselBlock.WROUGHT_IRON.get();
        var vessel = inventory.player.level().getBlockEntity(pos, MetalFoodVesselBlock.ENTITY.get())
            .filter(entity -> entity.getBlockState().is(block)).orElse(null);
        return new MetalFoodVesselMenu(id, inventory, vessel, block.columns());
    }

    MetalFoodVesselMenu(int id, Inventory inventory, MetalFoodVesselBlockEntity vessel) {
        this(id, inventory, vessel, vessel.vesselBlock().columns());
    }

    private MetalFoodVesselMenu(int id, Inventory inventory, @Nullable MetalFoodVesselBlockEntity vessel, int columns) {
        super(MetalFoodVesselBlock.MENU.get(), id, vessel);
        this.columns = columns;
        init(inventory, PLAYER_INVENTORY_OFFSET);
    }

    public int columns() {
        return columns;
    }

    public boolean isSealed() {
        return blockEntity == null || blockEntity.isSealed();
    }

    @Override
    public boolean stillValid(Player player) {
        return blockEntity != null && super.stillValid(player);
    }

    @Override
    public void onButtonPress(int buttonId, CompoundTag nbt) {
        if (buttonId == SEAL_BUTTON && player instanceof ServerPlayer && stillValid(player)) blockEntity.toggleSeal();
    }

    @Override
    protected void addContainerSlots() {
        // Keep the server's slot layout while the client closes a menu whose vessel is gone.
        var storage = blockEntity == null ? new ItemStackHandler(columns * 3) : blockEntity.getInventory();
        ISlotCallback callback = blockEntity == null ? new ISlotCallback() {} : blockEntity;
        int firstX = 8 + 9 * (9 - columns);
        for (int slot = 0; slot < columns * 3; slot++) {
            addSlot(new CallbackSlot(callback, storage, slot, firstX + 18 * (slot % columns), 19 + 18 * (slot / columns)) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return !isSealed() && super.mayPlace(stack);
                }

                @Override
                public boolean mayPickup(Player player) {
                    return !isSealed() && super.mayPickup(player);
                }
            });
        }
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (blockEntity == null || (slot >= 0 && slot < containerSlots && isSealed())) return;
        super.clicked(slot, button, type, player);
    }

    @Override
    protected boolean moveStack(ItemStack stack, int slot) {
        // TFC Container uses true to report that the transfer was refused.
        if (isSealed()) return true;
        if (slot < containerSlots) return !moveItemStackTo(stack, containerSlots, slots.size(), false);
        return !blockEntity.isItemValid(0, stack) || !moveItemStackTo(stack, 0, containerSlots, false);
    }
}
