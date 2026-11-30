package local.mcmod.rules;

import com.eerussianguy.firmalife.common.blockentities.ClimateReceiver;
import com.eerussianguy.firmalife.common.blockentities.ClimateType;
import javax.annotation.Nullable;
import net.dries007.tfc.client.TFCSounds;
import net.dries007.tfc.common.blockentities.InventoryBlockEntity;
import net.dries007.tfc.common.capabilities.SidedHandler;
import net.dries007.tfc.common.component.TFCComponents;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.component.food.FoodTrait;
import net.dries007.tfc.common.component.item.ItemListComponent;
import net.dries007.tfc.config.TFCConfig;
import net.dries007.tfc.util.Helpers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import static net.dries007.tfc.common.blocks.devices.SealableDeviceBlock.SEALED;

public final class MetalFoodVesselBlockEntity extends InventoryBlockEntity<ItemStackHandler> implements ClimateReceiver {
    private final SidedHandler<IItemHandler> automation;
    private boolean cellar;

    MetalFoodVesselBlockEntity(BlockPos pos, BlockState state) {
        super(MetalFoodVesselBlock.ENTITY.get(), pos, state, defaultInventory(((MetalFoodVesselBlock) state.getBlock()).columns() * 3),
            MetalFoodVesselBlock.MOD_ID);
        automation = new SidedHandler<>(VesselPreservation.automation(inventory, this::isSealed, true, true));
        if (TFCConfig.SERVER.largeVesselEnableAutomation.get()) {
            automation.on(VesselPreservation.automation(inventory, this::isSealed, true, false), side -> side != Direction.DOWN);
            automation.on(VesselPreservation.automation(inventory, this::isSealed, false, true), Direction.DOWN);
        }
    }

    MetalFoodVesselBlock vesselBlock() {
        return (MetalFoodVesselBlock) getBlockState().getBlock();
    }

    public boolean isSealed() {
        return getBlockState().getValue(SEALED);
    }

    private @Nullable Holder<FoodTrait> activeTrait() {
        return isSealed() ? vesselBlock().sealedTrait(cellar) : null;
    }

    void toggleSeal() {
        if (level instanceof ServerLevel server && server.setBlockAndUpdate(worldPosition, getBlockState().cycle(SEALED))) {
            sealChanged();
        }
    }

    void sealChanged() {
        VesselPreservation.updateInventory(inventory, activeTrait());
        Helpers.playSound(level, worldPosition, (isSealed() ? TFCSounds.CLOSE_VESSEL : TFCSounds.OPEN_VESSEL).get());
    }

    @Override
    public void setValid(Level level, BlockPos pos, boolean valid, int tier, ClimateType type) {
        if (type == ClimateType.CELLAR && !level.isClientSide()) {
            cellar = valid;
            VesselPreservation.updateInventory(inventory, activeTrait());
        }
    }

    @Override
    protected void onLoadAdditional() {
        super.onLoadAdditional();
        VesselPreservation.queueVesselCheck(this);
    }

    @Override
    public @Nullable IItemHandler getSidedInventory(@Nullable Direction direction) {
        return automation.get(direction);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        if (stack.isEmpty() || NestingRules.blocksStorageInsertion(stack)) return false;
        var food = FoodCapability.get(stack);
        return food != null && !food.isRotten();
    }

    @Override
    protected void insertLoot(int slot, ItemStack stack) {
        super.insertLoot(slot, VesselPreservation.withTrait(stack, activeTrait()));
    }

    @Override
    public MetalFoodVesselMenu createMenu(int id, Inventory inventory, Player player) {
        return new MetalFoodVesselMenu(id, inventory, this);
    }

    @Override
    public Component getDisplayName() {
        return customName != null ? customName : vesselBlock().getName();
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        var contents = input.getOrDefault(TFCComponents.CONTENTS.get(), ItemListComponent.EMPTY).contents();
        Holder<FoodTrait> trait = activeTrait();
        for (int slot = 0; slot < Math.min(contents.size(), inventory.getSlots()); slot++) {
            ItemStack stored = contents.get(slot);
            if (!stored.isEmpty()) inventory.setStackInSlot(slot, VesselPreservation.copyWithTrait(stored, trait));
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        if (isSealed()) {
            builder.set(TFCComponents.CONTENTS.get(), VesselPreservation.snapshot(inventory, vesselBlock().sealedTrait(false)));
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("inventory");
        tag.remove("CustomName");
        tag.remove("LootTable");
        tag.remove("LootTableSeed");
    }

    @Override
    public void ejectInventory() {
        if (level instanceof ServerLevel) {
            VesselPreservation.updateInventory(inventory, null);
            super.ejectInventory();
        }
    }
}
