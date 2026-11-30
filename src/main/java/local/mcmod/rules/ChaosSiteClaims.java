package local.mcmod.rules;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

/** Permanent encounter origins, indexed per dimension without loading their chunks. */
final class ChaosSiteClaims extends SavedData {
    private static final int WIDTH = 64;
    private static final Factory<ChaosSiteClaims> FACTORY = new Factory<>(ChaosSiteClaims::new, ChaosSiteClaims::load, null);
    private final Map<String, Map<Long, ChunkPos>> families = new HashMap<>();

    static ChaosSiteClaims get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "mc_mod_chaos_site_claims");
    }

    boolean occupied(String family, ChunkPos origin) {
        var cells = families.get(family);
        if (cells == null) return false;
        int cellX = Math.floorDiv(origin.x, WIDTH), cellZ = Math.floorDiv(origin.z, WIDTH);
        for (int x = cellX - 1; x <= cellX + 1; x++) {
            for (int z = cellZ - 1; z <= cellZ + 1; z++) {
                ChunkPos other = cells.get(ChunkPos.asLong(x, z));
                if (other != null && Math.abs(origin.x - other.x) < WIDTH && Math.abs(origin.z - other.z) < WIDTH)
                    return true;
            }
        }
        return false;
    }

    void claim(String family, ChunkPos origin) {
        index(family, origin);
        setDirty();
    }

    private void index(String family, ChunkPos origin) {
        long cell = ChunkPos.asLong(Math.floorDiv(origin.x, WIDTH), Math.floorDiv(origin.z, WIDTH));
        families.computeIfAbsent(family, key -> new HashMap<>()).put(cell, origin);
    }

    private static ChaosSiteClaims load(CompoundTag tag, HolderLookup.Provider registries) {
        var claims = new ChaosSiteClaims();
        for (String family : tag.getAllKeys())
            for (long origin : tag.getLongArray(family)) claims.index(family, new ChunkPos(origin));
        return claims;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        families.forEach((family, cells) -> tag.putLongArray(family,
            cells.values().stream().mapToLong(ChunkPos::toLong).toArray()));
        return tag;
    }
}
