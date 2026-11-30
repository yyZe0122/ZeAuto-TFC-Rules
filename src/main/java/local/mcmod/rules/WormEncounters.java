package local.mcmod.rules;

import com.github.alexthe666.alexsmobs.entity.EntityVoidWorm;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Shares encounter state across the heads of a split Void Worm. */
final class WormEncounters extends SavedData {
    private static final String ENCOUNTER_ID = "mc_mod_worm_encounter";
    private static final Factory<WormEncounters> FACTORY = new Factory<>(
        () -> new WormEncounters(new CompoundTag()), (tag, registries) -> new WormEncounters(tag.getCompound("encounters")), null);
    private final CompoundTag encounters;

    private WormEncounters(CompoundTag encounters) {
        this.encounters = encounters;
    }

    private static WormEncounters get(ServerLevel world) {
        return world.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, "mc_mod_worm_encounters");
    }

    static Encounter find(EntityVoidWorm worm) {
        var data = worm.getPersistentData();
        if (!(worm.level() instanceof ServerLevel world) || !data.hasUUID(ENCOUNTER_ID)) return null;
        var storage = get(world);
        UUID id = data.getUUID(ENCOUNTER_ID);
        var encounter = storage.encounters.getCompound(id.toString());
        return encounter.isEmpty() ? null
            : new Encounter(storage, id, encounter.getCompound("combat"), encounter.getCompound("heads"));
    }

    static Encounter create(ServerLevel world, UUID id, CompoundTag combat) {
        var storage = get(world);
        var heads = new CompoundTag();
        var encounter = new CompoundTag();
        encounter.put("combat", combat);
        encounter.put("heads", heads);
        storage.encounters.put(id.toString(), encounter);
        storage.setDirty();
        return new Encounter(storage, id, combat, heads);
    }

    record Encounter(WormEncounters storage, UUID id, CompoundTag combat, CompoundTag heads) {
        void attach(EntityVoidWorm worm) {
            worm.getPersistentData().putUUID(ENCOUNTER_ID, id);
        }

        void markChanged() { storage.setDirty(); }

        Set<String> headIds() { return heads.getAllKeys(); }

        void updateHead(EntityVoidWorm worm, boolean alive, double remaining) {
            var id = worm.getStringUUID();
            var head = heads.getCompound(id);
            float physicalMax = worm.getMaxHealth();
            if (head.getBoolean("alive") == alive && head.getDouble("remaining") == remaining
                && head.getFloat("physicalMax") == physicalMax) return;
            head.putBoolean("alive", alive);
            head.putDouble("remaining", remaining);
            head.putFloat("physicalMax", physicalMax);
            heads.put(id, head);
            markChanged();
        }

        double remaining() {
            double remaining = 0;
            for (String id : headIds()) {
                var head = heads.getCompound(id);
                if (head.getBoolean("alive")) remaining += head.getDouble("remaining");
            }
            return remaining;
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("encounters", encounters.copy());
        return tag;
    }
}
