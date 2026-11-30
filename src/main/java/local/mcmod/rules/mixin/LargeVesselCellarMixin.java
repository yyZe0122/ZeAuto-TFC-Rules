package local.mcmod.rules.mixin;

import com.eerussianguy.firmalife.common.blockentities.ClimateReceiver;
import com.eerussianguy.firmalife.common.blockentities.ClimateType;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import javax.annotation.Nullable;
import local.mcmod.rules.VesselPreservation;
import net.dries007.tfc.common.blockentities.InventoryBlockEntity;
import net.dries007.tfc.common.blockentities.LargeVesselBlockEntity;
import net.dries007.tfc.common.blockentities.LargeVesselBlockEntity.VesselInventory;
import net.dries007.tfc.common.blocks.ExtendedProperties;
import net.dries007.tfc.common.blocks.LargeVesselBlock;
import net.dries007.tfc.common.blocks.devices.SealableDeviceBlock;
import net.dries007.tfc.common.component.food.FoodTrait;
import net.dries007.tfc.common.component.food.FoodTraits;
import net.dries007.tfc.common.component.item.ItemListComponent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static net.dries007.tfc.common.blocks.devices.SealableDeviceBlock.SEALED;

@Mixin(value = LargeVesselBlockEntity.class, remap = false)
abstract class LargeVesselCellarMixin extends InventoryBlockEntity<VesselInventory> implements VesselPreservation.ClayCellarState {
    @Unique private boolean mcmod$cellar;
    @Unique private final IItemHandler[] mcmod$automation = new IItemHandler[Direction.values().length + 1];

    protected LargeVesselCellarMixin(BlockEntityType<?> type, BlockPos pos, BlockState state,
            InventoryFactory<VesselInventory> factory) {
        super(type, pos, state, factory);
    }

    @Override
    public void setValid(Level level, BlockPos pos, boolean valid, int tier, ClimateType type) {
        if (type == ClimateType.CELLAR && !level.isClientSide()) {
            mcmod$cellar = valid;
            VesselPreservation.updateInventory(inventory, mcmod$isSealed() ? mcmod$sealedTrait() : null);
        }
    }

    @Override
    public boolean mcmod$isInCellar() {
        return mcmod$cellar;
    }

    @Unique
    private boolean mcmod$isSealed() {
        return getBlockState().getValue(SEALED);
    }

    @Unique
    private Holder<FoodTrait> mcmod$sealedTrait() {
        return mcmod$cellar ? VesselPreservation.CELLAR_CLAY : FoodTraits.PRESERVED;
    }

    @Override
    protected void onLoadAdditional() {
        super.onLoadAdditional();
        VesselPreservation.queueVesselCheck(this);
    }

    @Override
    public @Nullable IItemHandler getSidedInventory(@Nullable Direction direction) {
        IItemHandler original = super.getSidedInventory(direction);
        if (original == null) return null;
        int index = direction == null ? mcmod$automation.length - 1 : direction.ordinal();
        if (mcmod$automation[index] == null) {
            mcmod$automation[index] = VesselPreservation.automation(original, this::mcmod$isSealed,
                direction != Direction.DOWN, direction == null || direction == Direction.DOWN);
        }
        return mcmod$automation[index];
    }

    @WrapOperation(method = {"onSeal()V", "insertLoot(ILnet/minecraft/world/item/ItemStack;)V"},
        at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/common/component/food/FoodCapability;applyTrait(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/Holder;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack mcmod$applySealedTrait(ItemStack stack, Holder<FoodTrait> nativeTrait, Operation<ItemStack> original) {
        return VesselPreservation.withTrait(stack, mcmod$sealedTrait());
    }

    @WrapOperation(method = "onUnseal()V",
        at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/common/component/food/FoodCapability;removeTrait(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/Holder;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack mcmod$removeVesselTraits(ItemStack stack, Holder<FoodTrait> nativeTrait, Operation<ItemStack> original) {
        return VesselPreservation.withTrait(stack, null);
    }

    @ModifyVariable(method = "insertLoot(ILnet/minecraft/world/item/ItemStack;)V",
        at = @At("HEAD"), argsOnly = true)
    private ItemStack mcmod$removeOpenLootTraits(ItemStack stack) {
        return mcmod$isSealed() ? stack : VesselPreservation.withTrait(stack, null);
    }

    @Inject(method = "applyImplicitComponents(Lnet/minecraft/world/level/block/entity/BlockEntity$DataComponentInput;)V",
        at = @At("TAIL"))
    private void mcmod$normalizePlacedContents(DataComponentInput input, CallbackInfo ci) {
        VesselPreservation.updateInventory(inventory, mcmod$isSealed() ? mcmod$sealedTrait() : null);
    }

    @WrapOperation(method = "collectImplicitComponents(Lnet/minecraft/core/component/DataComponentMap$Builder;)V",
        at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/common/component/item/ItemListComponent;of(Lnet/neoforged/neoforge/items/IItemHandler;)Lnet/dries007/tfc/common/component/item/ItemListComponent;"))
    private ItemListComponent mcmod$outsideSnapshot(IItemHandler inventory, Operation<ItemListComponent> original) {
        return VesselPreservation.snapshot(inventory, FoodTraits.PRESERVED);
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

    @Mixin(value = LargeVesselBlock.class, remap = false)
    public abstract static class BlockHooks extends SealableDeviceBlock {
        protected BlockHooks(ExtendedProperties properties) {
            super(properties);
        }

        @Override
        public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
            super.setPlacedBy(level, pos, state, placer, stack);
            if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof ClimateReceiver vessel) {
                vessel.findClimateStation(level, pos);
            }
        }

        @Override
        protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
            if (level.getBlockEntity(pos) instanceof ClimateReceiver vessel) {
                VesselPreservation.recheckCellar(vessel, level, pos);
            }
        }
    }
}
