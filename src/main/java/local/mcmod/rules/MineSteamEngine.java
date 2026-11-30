package local.mcmod.rules;

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;

public final class MineSteamEngine extends HorizontalKineticBlock implements IBE<MineSteamEngine.Engine> {
    public MineSteamEngine(Properties properties) { super(properties); }

    @Override public Class<Engine> getBlockEntityClass() { return Engine.class; }
    @Override public BlockEntityType<Engine> getBlockEntityType() { return IndustrialMaterials.MINE_ENGINE_TYPE.get(); }
    @Override public Direction.Axis getRotationAxis(BlockState state) { return state.getValue(HORIZONTAL_FACING).getAxis(); }
    @Override public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction side) {
        return side == state.getValue(HORIZONTAL_FACING);
    }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (level.getBlockEntity(pos) instanceof Engine engine && engine.running)
            level.addParticle(net.minecraft.core.particles.ParticleTypes.CLOUD, pos.getX()+.5, pos.getY()+1, pos.getZ()+.5, 0,.035,0);
    }

    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        var engine = getBlockEntity(level, pos);
        if (engine == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (stack.isEmpty() && hand == InteractionHand.MAIN_HAND) {
            ItemStack offhand = player.getOffhandItem();
            if (engine.fuel.insertItem(0, offhand, true).getCount() < offhand.getCount()
                    || canTransferFluid(offhand, player, engine.water))
                return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.getCapability(Capabilities.FluidHandler.ITEM) != null) {
            if (level.isClientSide) {
                if (canTransferFluid(stack, player, engine.water)) {
                    return ItemInteractionResult.SUCCESS;
                }
            } else if (FluidUtil.interactWithFluidHandler(player, hand, engine.water)) {
                return ItemInteractionResult.CONSUME;
            }
        }
        int offered = stack.getCount();
        if (engine.fuel.insertItem(0, stack, true).getCount() == offered)
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        ItemStack remainder = engine.fuel.insertItem(0, stack.copy(), false);
        if (!player.getAbilities().instabuild) stack.shrink(offered - remainder.getCount());
        return ItemInteractionResult.CONSUME;
    }

    private static boolean canTransferFluid(ItemStack stack, Player player, FluidTank water) {
        var inv = player.getCapability(Capabilities.ItemHandler.ENTITY);
        return inv != null && (FluidUtil.tryFillContainerAndStow(stack, water, inv, Integer.MAX_VALUE, player, false).isSuccess()
            || FluidUtil.tryEmptyContainerAndStow(stack, water, inv, Integer.MAX_VALUE, player, false).isSuccess());
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof Engine engine) {
            if (player.isShiftKeyDown() && !engine.fuel.getStackInSlot(0).isEmpty()) {
                player.getInventory().placeItemBackInInventory(engine.fuel.extractItem(0, Integer.MAX_VALUE, false));
            }
            player.displayClientMessage(engine.status(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof Engine engine) {
            popResource(level, pos, engine.fuel.extractItem(0, Integer.MAX_VALUE, false));
        }
        super.onRemove(state, level, pos, next, moving);
    }

    static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, IndustrialMaterials.MINE_ENGINE_TYPE.get(),
            (engine, face) -> engine.water);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, IndustrialMaterials.MINE_ENGINE_TYPE.get(),
            (engine, face) -> engine.fuel);
    }

    public static final class Engine extends GeneratingKineticBlockEntity {
        private boolean running;
        private boolean syncPending;
        private int burnTime;
        private int waterPhase;
        private final ItemStackHandler fuel = new ItemStackHandler(1) {
            @Override public boolean isItemValid(int slot, ItemStack stack) {
                return !stack.isEmpty() && !stack.hasCraftingRemainingItem() && stack.getBurnTime(RecipeType.SMELTING) > 0;
            }
            @Override protected void onContentsChanged(int slot) { contentsChanged(); }
        };
        // TFC also tags salt water and spring water as vanilla water. Use the freshwater fluid types.
        private final FluidTank water = new FluidTank(4000, stack -> stack.getFluid().isSame(net.minecraft.world.level.material.Fluids.WATER)
            || net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(stack.getFluid()).toString().equals("tfc:river_water")) {
            @Override protected void onContentsChanged() { contentsChanged(); }
        };

        public Engine(BlockPos pos, BlockState state) { super(IndustrialMaterials.MINE_ENGINE_TYPE.get(), pos, state); }

        private void contentsChanged() {
            setChanged();
            syncPending = true;
        }

        @Override public void tick() {
            super.tick();
            if (level.isClientSide) return;
            boolean hasWater = !water.isEmpty();
            if (hasWater && burnTime <= 0 && fuel.isItemValid(0, fuel.getStackInSlot(0))) {
                burnTime = fuel.extractItem(0, 1, false).getBurnTime(RecipeType.SMELTING);
            }
            boolean ready = hasWater && burnTime > 0;
            if (ready) {
                burnTime--;
                if (++waterPhase >= 3) {
                    waterPhase = 0;
                    water.drain(1, FluidAction.EXECUTE);
                } else {
                    // Burn time and water phase still need saving between drains.
                    contentsChanged();
                }
            }
            if (running != ready) {
                running = ready;
                updateGeneratedRotation();
                notifyUpdate();
                syncPending = false;
            } else if (syncPending && level.getGameTime() % 20 == 0) {
                sendData();
                syncPending = false;
            }
        }

        @Override public float getGeneratedSpeed() { return running ? 16 : 0; }
        @Override public float calculateAddedStressCapacity() { return lastCapacityProvided = 32; }

        private Component status() {
            String key = running ? "running" : water.isEmpty() ? "dry" : "unfueled";
            return Component.translatable("mc_mod_rules.mine_engine.status", Component.translatable("mc_mod_rules.mine_engine." + key),
                water.getFluidAmount(), Math.ceilDiv(burnTime, 20), fuel.getStackInSlot(0).getCount());
        }
        @Override public boolean addToGoggleTooltip(List<Component> tooltip, boolean sneaking) {
            super.addToGoggleTooltip(tooltip, sneaking);
            tooltip.add(status());
            return true;
        }
        @Override protected void write(CompoundTag tag, HolderLookup.Provider lookup, boolean packet) {
            super.write(tag, lookup, packet);
            tag.put("Water", water.writeToNBT(lookup, new CompoundTag()));
            tag.put("Fuel", fuel.serializeNBT(lookup));
            tag.putInt("BurnTime", burnTime);
            tag.putInt("WaterPhase", waterPhase);
            tag.putBoolean("Running", running);
        }
        @Override protected void read(CompoundTag tag, HolderLookup.Provider lookup, boolean packet) {
            super.read(tag, lookup, packet);
            water.readFromNBT(lookup, tag.getCompound("Water"));
            fuel.deserializeNBT(lookup, tag.getCompound("Fuel"));
            burnTime = tag.getInt("BurnTime");
            waterPhase = Mth.clamp(tag.getInt("WaterPhase"), 0, 2);
            running = tag.getBoolean("Running");
        }
    }
}
