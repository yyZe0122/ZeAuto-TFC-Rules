package local.mcmod.rules;

import it.ramp.create_quarry.content.quarry.QuarryBlockEntity;
import it.ramp.create_quarry.registry.ModBlockEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.ItemStackHandler;

public final class QuarryDrill extends ItemStackHandler {
    private static final String DROP_CANDIDATE = "McModDropCandidate";

    public interface Carrier {
        QuarryDrill mcmod$drill();
    }

    private record DropCandidate(BlockPos pos, BlockState state, List<ItemStack> drops) {}

    private final QuarryBlockEntity machine;
    private DropCandidate candidate;
    public boolean supported;
    public boolean waitingForChunk;

    public QuarryDrill(QuarryBlockEntity machine) {
        super(1);
        this.machine = machine;
    }

    public static QuarryDrill on(QuarryBlockEntity machine) { return ((Carrier) machine).mcmod$drill(); }

    static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.QUARRY.get(),
            (machine, side) -> side == Direction.UP || side == null ? on(machine) : null);
    }

    public ItemStack bit() { return getStackInSlot(0); }

    public void validateCandidate(ServerLevel level, BlockPos pos) {
        discardUnlessAt(pos);
        if (candidate != null && !waitingForChunk && candidate.state != level.getBlockState(pos)) clearCandidate();
    }

    public void discardUnlessAt(BlockPos pos) {
        if (candidate != null && !candidate.pos.equals(pos)) clearCandidate();
    }

    public List<ItemStack> dropsFor(BlockPos pos, BlockState state, Supplier<List<ItemStack>> roll) {
        if (candidate == null || !candidate.pos.equals(pos) || candidate.state != state) {
            List<ItemStack> drops = roll.get();
            candidate = new DropCandidate(pos.immutable(), state, drops.stream().map(ItemStack::copy).toList());
            machine.setChanged();
            return drops;
        }
        return candidate.drops.stream().map(ItemStack::copy).toList();
    }

    public void clearCandidate() {
        if (candidate == null) return;
        candidate = null;
        machine.setChanged();
    }

    public void writeCandidate(CompoundTag tag, HolderLookup.Provider registries) {
        if (candidate == null) return;
        var saved = new CompoundTag();
        saved.putLong("Position", candidate.pos.asLong());
        saved.put("State", NbtUtils.writeBlockState(candidate.state));
        var drops = new ListTag();
        for (var stack : candidate.drops) drops.add(stack.saveOptional(registries));
        saved.put("Drops", drops);
        tag.put(DROP_CANDIDATE, saved);
    }

    public void readCandidate(CompoundTag tag, HolderLookup.Provider registries) {
        candidate = null;
        if (!tag.contains(DROP_CANDIDATE, Tag.TAG_COMPOUND)) return;
        var saved = tag.getCompound(DROP_CANDIDATE);
        var state = NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), saved.getCompound("State"));
        var drops = new ArrayList<ItemStack>();
        for (var stack : saved.getList("Drops", Tag.TAG_COMPOUND)) drops.add(ItemStack.parseOptional(registries, (CompoundTag) stack));
        candidate = new DropCandidate(BlockPos.of(saved.getLong("Position")), state, drops);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) { return IndustrialMaterials.isHead(stack); }

    @Override
    public int getSlotLimit(int slot) { return 1; }

    @Override
    protected void onContentsChanged(int slot) {
        machine.setChanged();
        machine.sendData();
    }

    public void cut() {
        var bit = bit();
        int damage = bit.getDamageValue() + 1;
        if (damage >= bit.getMaxDamage()) {
            setStackInSlot(0, ItemStack.EMPTY);
        } else {
            bit.setDamageValue(damage);
            machine.setChanged();
        }
    }
}
