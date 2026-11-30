package local.mcmod.rules;

import net.dries007.tfc.common.entities.prey.TFCFrog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.frog.Tadpole;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;

public final class FrogClutches extends SavedData {
    public static final String FAMILIARITY = "mc_mod_inherited_familiarity";
    private static final Factory<FrogClutches> FACTORY = new Factory<>(() -> new FrogClutches(new CompoundTag()),
            (tag, registries) -> new FrogClutches(tag), null);
    private final CompoundTag eggs;
    private float hatching;
    private Tadpole growing;

    private FrogClutches(CompoundTag eggs) { this.eggs = eggs; }

    public static FrogClutches get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "mc_mod_frog_clutches");
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        return tag.merge(eggs);
    }

    public void lay(BlockPos pos, float familiarity) {
        if (familiarity > 0f) {
            eggs.putFloat(Long.toString(pos.asLong()), familiarity);
            setDirty();
        } else {
            remove(pos);
        }
    }

    public void remove(BlockPos pos) {
        String key = Long.toString(pos.asLong());
        if (eggs.contains(key)) {
            eggs.remove(key);
            setDirty();
        }
    }

    public void hatch(ServerLevel level, BlockPos pos, Runnable spawn) {
        float previous = hatching;
        hatching = eggs.getFloat(Long.toString(pos.asLong()));
        try {
            spawn.run();
        } finally {
            hatching = previous;
            if (!level.captureBlockSnapshots && !level.restoringBlockSnapshots && !level.getBlockState(pos).is(Blocks.FROGSPAWN)) remove(pos);
        }
    }

    public void tagTadpole(Entity tadpole) {
        if (hatching > 0f) tadpole.getPersistentData().putFloat(FAMILIARITY, hatching);
    }

    public void grow(Tadpole tadpole, Runnable convert) {
        Tadpole previous = growing;
        growing = tadpole;
        try { convert.run(); } finally { growing = previous; }
    }

    public void finishGrowth(TFCFrog frog) {
        if (growing != null && frog.position().equals(growing.position())) {
            Tadpole tadpole = growing;
            growing = null;
            float familiarity = tadpole.getPersistentData().getFloat(FAMILIARITY);
            if (familiarity > 0f) frog.setFamiliarity(familiarity);
        }
    }
}
