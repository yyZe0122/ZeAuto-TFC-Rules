package local.mcmod.rules;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.ramp.create_quarry.content.quarry.QuarryBlock;
import it.ramp.create_quarry.content.quarry.QuarryBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

public final class QuarryFluidDelivery extends SavedData {
    private static final Factory<QuarryFluidDelivery> FACTORY = new Factory<>(QuarryFluidDelivery::new, QuarryFluidDelivery::load, null);
    private final Long2ObjectOpenHashMap<FluidStack> pending = new Long2ObjectOpenHashMap<>();

    private static QuarryFluidDelivery get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "mc_mod_quarry_fluid_delivery");
    }

    public static boolean waiting(ServerLevel level, BlockPos machine) {
        return get(level).pending.containsKey(machine.asLong());
    }

    public static void retain(ServerLevel level, QuarryBlockEntity machine, FluidStack fluid) {
        BlockPos pos = machine.getBlockPos();
        if (!(level.getBlockState(pos).getBlock() instanceof QuarryBlock) || level.getBlockEntity(pos) != machine) {
            deliverNearby(level, pos, fluid);
            return;
        }
        var delivery = get(level);
        delivery.pending.put(pos.asLong(), fluid);
        delivery.setDirty();
    }

    public static void finish(ServerLevel level, BlockPos machine) {
        var delivery = get(level);
        FluidStack fluid = delivery.pending.remove(machine.asLong());
        if (fluid == null) return;
        delivery.setDirty();
        deliverNearby(level, machine, fluid);
    }

    static void tick(ServerLevel level) {
        var delivery = get(level);
        if (delivery.pending.isEmpty()) return;
        for (long key : delivery.pending.keySet().toLongArray()) {
            BlockPos machine = BlockPos.of(key);
            if (!level.hasChunkAt(machine)) continue;
            // Tank callbacks can remove the quarry while a delivery is in flight.
            FluidStack fluid = delivery.pending.remove(key);
            if (fluid == null) continue;
            if (!(level.getBlockEntity(machine) instanceof QuarryBlockEntity owner)) {
                delivery.setDirty();
                continue;
            }
            int offered = fluid.getAmount();
            try {
                deliverNearby(level, machine, fluid);
            } finally {
                boolean keep = !fluid.isEmpty() && level.getBlockEntity(machine) == owner;
                if (keep) delivery.pending.put(key, fluid);
                if (!keep || fluid.getAmount() != offered) delivery.setDirty();
            }
        }
    }

    private static void deliverNearby(ServerLevel level, BlockPos machine, FluidStack fluid) {
        for (Direction direction : Direction.values()) {
            BlockPos neighbor = machine.relative(direction);
            if (!level.hasChunkAt(neighbor)) continue;
            var tank = level.getCapability(Capabilities.FluidHandler.BLOCK, neighbor, direction.getOpposite());
            if (tank == null) continue;
            int offered = fluid.getAmount();
            fluid.shrink(Math.clamp(tank.fill(fluid.copy(), FluidAction.EXECUTE), 0, offered));
            if (fluid.isEmpty()) break;
        }
    }

    private static QuarryFluidDelivery load(CompoundTag tag, HolderLookup.Provider registries) {
        var delivery = new QuarryFluidDelivery();
        for (var raw : tag.getList("Pending", Tag.TAG_COMPOUND)) {
            var saved = (CompoundTag) raw;
            var fluid = FluidStack.parseOptional(registries, saved.getCompound("Fluid"));
            if (!fluid.isEmpty()) delivery.pending.put(saved.getLong("Machine"), fluid);
        }
        return delivery;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var list = new ListTag();
        pending.long2ObjectEntrySet().fastForEach(entry -> {
            var saved = new CompoundTag();
            saved.putLong("Machine", entry.getLongKey());
            saved.put("Fluid", entry.getValue().saveOptional(registries));
            list.add(saved);
        });
        tag.put("Pending", list);
        return tag;
    }
}
