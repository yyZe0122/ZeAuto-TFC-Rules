package local.mcmod.rules;

import net.dries007.tfc.client.overworld.SolarCalculator;
import net.dries007.tfc.world.chunkdata.ChunkData;
import net.dries007.tfc.world.region.Units;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;

public final class LateSpawns {
    // Scope follows MobSpawnController's natural-spawning pass for a single chunk.
    private static final ThreadLocal<LateSpawns> CURRENT = ThreadLocal.withInitial(LateSpawns::new);
    private ServerLevel level;
    public boolean checkingBonus;
    public boolean extraPass;

    private LateSpawns() {}

    public static LateSpawns current() {
        return CURRENT.get();
    }

    public void begin(ServerLevel candidateLevel) {
        boolean late = candidateLevel.dimension() == Level.OVERWORLD
            && EncounterCalendar.day(candidateLevel) >= 180;
        level = late ? candidateLevel : null;
        extraPass = false;
    }

    public void end() {
        level = null;
        extraPass = false;
    }

    public boolean inLatePhase() {
        return level != null;
    }

    public boolean eligibleAt(BlockPos pos, ChunkPos target, ChunkAccess source) {
        if (SolarCalculator.getSkyDarken(level, pos) >= 4) return true;
        ChunkAccess chunk = target.equals(source.getPos()) ? source
            : level.getChunkSource().getChunkNow(target.x, target.z);
        if (chunk == null) return false;
        ChunkData data = ChunkData.get(chunk);
        return data.status() == ChunkData.Status.FULL
            && pos.getY() + 1 < data.getRockData().getSurfaceHeight()[Units.index(pos.getX(), pos.getZ())]
            && !level.canSeeSky(pos);
    }
}
