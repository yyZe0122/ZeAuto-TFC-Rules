package local.mcmod.rules;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.blay09.mods.waystones.api.WaystoneOrigin;
import net.blay09.mods.waystones.api.WaystoneTypes;
import net.blay09.mods.waystones.core.WaystoneManagerImpl;
import net.dries007.tfc.world.TFCChunkGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

@EventBusSubscriber(modid = "mc_mod_rules")
public final class ArrayLayout {
    private static final int WIDTH = 64;
    private static final int MIN_SPACING = 1500;
    static final Codec<ArrayLayout> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("spawn_chunk").forGetter((ArrayLayout layout) -> layout.spawnChunk.toLong()),
            BlockPos.CODEC.listOf().fieldOf("cores").forGetter(ArrayLayout::positions)
    ).apply(i, ArrayLayout::new));
    // Publish the layout to generation workers only after TFC has settled the shared spawn.
    private static final Map<ServerLevel, ArrayLayout> LEVELS = new ConcurrentHashMap<>();
    private final ChunkPos spawnChunk;
    private final Map<Long, BlockPos> cores = new HashMap<>();

    private ArrayLayout(long spawnChunk, List<BlockPos> positions) {
        this.spawnChunk = new ChunkPos(spawnChunk);
        positions.forEach(this::remember);
    }

    static ArrayLayout atSpawn(ServerLevel level) {
        BlockPos spawn = level.hasData(AncientArrays.INITIAL_CORE)
                ? level.getData(AncientArrays.INITIAL_CORE) : level.getLevelData().getSpawnPos();
        return new ArrayLayout(new ChunkPos(spawn).toLong(), List.of());
    }

    static ArrayLayout get(ServerLevel level) { return LEVELS.get(level); }

    int regionX(int chunkX) { return Math.floorDiv(chunkX - spawnChunk.x + WIDTH / 2, WIDTH); }
    int regionZ(int chunkZ) { return Math.floorDiv(chunkZ - spawnChunk.z + WIDTH / 2, WIDTH); }

    ChunkPos candidate(long seed, ChunkPos chunk) {
        int rx = regionX(chunk.x), rz = regionZ(chunk.z);
        var random = RandomSource.create(seed ^ Mth.getSeed(rx, 98173, rz));
        return new ChunkPos(spawnChunk.x - WIDTH / 2 + rx * WIDTH + random.nextInt(WIDTH),
                spawnChunk.z - WIDTH / 2 + rz * WIDTH + random.nextInt(WIDTH));
    }

    private void remember(BlockPos core) {
        cores.put(ChunkPos.asLong(regionX(core.getX() >> 4), regionZ(core.getZ() >> 4)), core);
    }

    private synchronized List<BlockPos> positions() { return List.copyOf(cores.values()); }

    synchronized BlockPos coreAt(int rx, int rz) { return cores.get(ChunkPos.asLong(rx, rz)); }

    synchronized boolean placeWild(WorldGenLevel level, BlockPos core) {
        // Check and place together: neighboring chunks may decorate on different workers.
        int x = core.getX(), z = core.getZ();
        for (int rx = regionX((x - MIN_SPACING) >> 4); rx <= regionX((x + MIN_SPACING) >> 4); rx++) {
            for (int rz = regionZ((z - MIN_SPACING) >> 4); rz <= regionZ((z + MIN_SPACING) >> 4); rz++) {
                BlockPos other = coreAt(rx, rz);
                if (other != null && !core.equals(other)
                        && AncientArrayGeneration.distanceSquared(other, x, z) < (long) MIN_SPACING * MIN_SPACING) return false;
            }
        }
        if (!AncientArrayGeneration.build(level, core)) return false;
        remember(core);
        return true;
    }

    private static void open(ServerLevel level) {
        ArrayLayout layout = level.getData(AncientArrays.LAYOUT);
        if (level.hasData(AncientArrays.INITIAL_CORE)) layout.remember(level.getData(AncientArrays.INITIAL_CORE));
        var server = level.getServer();
        // Include stations already registered in Waystones when upgrading a world.
        WaystoneManagerImpl.get(server).getWaystonesByType(WaystoneTypes.WAYSTONE)
                .filter(station -> station.getOrigin() == WaystoneOrigin.WILDERNESS && station.getDimension() == Level.OVERWORLD)
                .forEach(station -> {
                    layout.remember(station.getPos());
                    AncientArrays.shareDiscovered(server, station);
                });
        LEVELS.put(level, layout);
    }

    @SubscribeEvent
    public static void load(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD
                && level.getChunkSource().getGenerator() instanceof TFCChunkGenerator
                && (level.hasData(AncientArrays.INITIAL_CORE) || level.getServer().getWorldData().overworldData().isInitialized()))
            open(level);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void createSpawn(LevelEvent.CreateSpawnPosition event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || !(level.getChunkSource().getGenerator() instanceof TFCChunkGenerator)
                || level.hasData(AncientArrays.INITIAL_CORE)) return;
        // TFC sets its final shared spawn and cancels the vanilla search.
        BlockPos spawn = event.getSettings().getSpawnPos();
        BlockPos core = AncientArrayGeneration.buildSpawn(level, spawn);
        if (core != null) level.setData(AncientArrays.INITIAL_CORE, core);
        else LogUtils.getLogger().warn("Could not place the initial ancient array in spawn chunk {}", new ChunkPos(spawn));
        open(level);
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) LEVELS.remove(level);
    }

    public static boolean isSpawnCore(ServerLevel level, BlockPos pos) {
        if (!level.hasData(AncientArrays.INITIAL_CORE)) return false;
        BlockPos base = level.getData(AncientArrays.INITIAL_CORE);
        return base.getX() == pos.getX() && base.getZ() == pos.getZ()
                && (base.getY() == pos.getY() || base.getY() + 1 == pos.getY())
                && AncientArrays.core(level.getBlockState(pos));
    }
}
