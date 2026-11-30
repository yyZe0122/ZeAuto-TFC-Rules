package local.mcmod.rules;

import com.mojang.logging.LogUtils;
import java.lang.StackWalker.StackFrame;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.blockentities.PileBlockEntity;
import net.dries007.tfc.common.blocks.GroundcoverBlockType;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

public final class ChaosSites {
    private static final TagKey<Structure> SITES = TagKey.create(Registries.STRUCTURE,
        ResourceLocation.fromNamespaceAndPath("mc_mod", "calendar_sites"));
    private static final Supplier<AttachmentType<CompoundTag>> RECORD = AncientArrays.ATTACHMENTS.register("chaos_site",
        () -> AttachmentType.builder(() -> new CompoundTag()).serialize(CompoundTag.CODEC).build());
    private static final WeakHashMap<ServerLevel, Candidates> QUEUES = new WeakHashMap<>();
    private static final int CLEARANCE = 128;
    private static final StackWalker STACK = StackWalker.getInstance();
    private static final ThreadLocal<PlacementBatch> PLACEMENTS = new ThreadLocal<>();
    private static final ThreadLocal<Map<Edit, BreakAttempt>> BREAKS = new ThreadLocal<>();

    private record Edit(ServerLevel level, BlockPos pos) {}
    private record BreakAttempt(BlockEvent.BreakEvent event, List<StackFrame> callers, PlacementBatch batch) {}

    private static final class PlacementBatch {
        final Map<Edit, BlockState> changes = new HashMap<>();
        boolean captureWrites;

        PlacementBatch(boolean captureWrites) { this.captureWrites = captureWrites; }
    }

    private static final class Candidates {
        final LinkedHashSet<ChunkPos> ready = new LinkedHashSet<>();
        final LinkedHashSet<ChunkPos> nextPhase = new LinkedHashSet<>();
        double chance;
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(ChaosSites::loaded);
        NeoForge.EVENT_BUS.addListener(ChaosSites::unloaded);
        NeoForge.EVENT_BUS.addListener(ChaosSites::tick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ChaosSites::broken);
    }

    public static boolean deferred(WorldGenLevel level, Structure structure) {
        return level.getLevel().dimension() == Level.OVERWORLD
            && level.registryAccess().registryOrThrow(Registries.STRUCTURE).wrapAsHolder(structure).is(SITES);
    }

    static double calendarChance(ServerLevel level) {
        return EncounterCalendar.siteChance(level);
    }

    private static String family(ResourceLocation id) {
        return switch (id.getPath()) {
            case "clown_caravan_plains", "clown_caravan_savanna", "clown_caravan_taiga" -> "born_in_chaos_v1:clown_caravan";
            case "dark_tower_forest", "dark_tower_plain", "dark_tower_taiga" -> "born_in_chaos_v1:dark_tower";
            case "observation_tower_forest", "observation_tower_plains" -> "born_in_chaos_v1:observation_tower";
            default -> id.toString();
        };
    }

    private static void loaded(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        boolean hasStart = chunk.getAllStarts().keySet().stream().anyMatch(s -> deferred(level, s));
        if (!hasStart && chunk.getAllReferences().keySet().stream().noneMatch(s -> deferred(level, s))) return;
        var record = chunk.getData(RECORD);
        if (event.isNewChunk() && !record.contains("Terrain")) {
            // This runs at the first full chunk load, after features and before players can edit it.
            record.putLongArray("Terrain", terrain(chunk, 0, 0, 15, 15));
            chunk.setUnsaved(true);
        }
        if (hasStart) QUEUES.computeIfAbsent(level, k -> new Candidates()).ready.add(chunk.getPos());
    }

    private static void unloaded(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var candidates = QUEUES.get(level);
        if (candidates == null) return;
        candidates.ready.remove(event.getChunk().getPos());
        candidates.nextPhase.remove(event.getChunk().getPos());
    }

    // Protect player edits even when a player later puts the original material back.
    public static void playerEdited(ServerLevel level, BlockPos pos) {
        protectColumn(level, pos.getX(), pos.getZ());
    }

    public static boolean placementInProgress(ServerLevel level) {
        return PLACEMENTS.get() != null || level.captureBlockSnapshots || level.restoringBlockSnapshots;
    }

    public static <T> T placementBatch(boolean captureWrites, Supplier<T> action) {
        var active = PLACEMENTS.get();
        if (active != null) {
            boolean previous = active.captureWrites;
            active.captureWrites |= captureWrites;
            try {
                return action.get();
            } finally {
                active.captureWrites = previous;
            }
        }
        var batch = new PlacementBatch(captureWrites);
        PLACEMENTS.set(batch);
        try {
            return action.get();
        } finally {
            try {
                batch.changes.forEach((edit, before) -> {
                    var chunk = edit.level.getChunkSource().getChunkNow(edit.pos.getX() >> 4, edit.pos.getZ() >> 4);
                    if (chunk != null && chunk.getBlockState(edit.pos) != before) playerEdited(edit.level, edit.pos);
                });
            } finally {
                PLACEMENTS.remove();
            }
        }
    }

    public static void beforePlacementWrite(ServerLevel level, BlockPos pos) {
        var batch = PLACEMENTS.get();
        if (batch == null || !batch.captureWrites) return;
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk != null && chunk.hasData(RECORD))
            batch.changes.putIfAbsent(new Edit(level, pos.immutable()), chunk.getBlockState(pos));
    }

    public static void placementAccepted(BlockSnapshot snapshot) {
        var batch = PLACEMENTS.get();
        if (batch != null && snapshot.getLevel() instanceof ServerLevel level)
            batch.changes.putIfAbsent(new Edit(level, snapshot.getPos().immutable()), snapshot.getState());
    }

    public static void committedEdit(ServerLevel level, BlockPos pos, BlockState before) {
        if (level.restoringBlockSnapshots || level.getBlockState(pos) == before) return;
        var batch = PLACEMENTS.get();
        if (batch != null) batch.changes.putIfAbsent(new Edit(level, pos.immutable()), before);
        else if (!level.captureBlockSnapshots) playerEdited(level, pos);
    }

    private static void protectColumn(ServerLevel level, int x, int z) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        if (chunk != null && chunk.hasData(RECORD)) {
            var record = chunk.getData(RECORD);
            int index = (z & 15) * 16 + (x & 15);
            long[] bits = record.contains("Edits") ? record.getLongArray("Edits") : new long[4];
            long mask = 1L << (index & 63);
            if ((bits[index >> 6] & mask) == 0) {
                bits[index >> 6] |= mask;
                record.putLongArray("Edits", bits);
                chunk.setUnsaved(true);
            }
        }
    }

    private static boolean seasonalPile(BlockState state) {
        return state.is(TFCBlocks.SNOW_PILE.get()) || state.is(TFCBlocks.ICE_PILE.get());
    }

    private static void broken(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = e.getPos();
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null || !chunk.hasData(RECORD)) return;

        // The posting method may still be suspended in the event or may have already returned.
        // Keep its callers so only a write in that active tool call can confirm the edit.
        var callers = STACK.walk(frames -> frames.dropWhile(frame -> !eventDispatch(frame))
            .dropWhile(frame -> eventDispatch(frame) || vanillaBreakHook(frame)).toList());
        if (callers.isEmpty()) return;
        var breaks = BREAKS.get();
        if (breaks == null) {
            breaks = new HashMap<>();
            BREAKS.set(breaks);
        }
        breaks.put(new Edit(level, pos.immutable()), new BreakAttempt(e, callers, PLACEMENTS.get()));
    }

    private static boolean eventDispatch(StackFrame frame) {
        return frame.getClassName().equals("net.neoforged.bus.EventBus") && frame.getMethodName().equals("post");
    }

    private static boolean vanillaBreakHook(StackFrame frame) {
        return frame.getClassName().equals("net.neoforged.neoforge.common.CommonHooks") && frame.getMethodName().equals("fireBlockBreak");
    }

    private static boolean sameMethod(StackFrame a, StackFrame b) {
        return a.getClassName().equals(b.getClassName()) && a.getMethodName().equals(b.getMethodName())
            && a.getDescriptor().equals(b.getDescriptor());
    }

    public static BlockState beforeBreakWrite(ServerLevel level, BlockPos pos) {
        var breaks = BREAKS.get();
        if (breaks == null || level.restoringBlockSnapshots) return null;
        var edit = new Edit(level, pos);
        var mark = breaks.get(edit);
        if (mark == null || mark.batch != PLACEMENTS.get()) return null;
        BlockState before = mark.event.getState();
        if (mark.event.isCanceled() || level.getBlockState(pos) != before) {
            breaks.remove(edit);
            return null;
        }
        boolean sameCall = STACK.walk(frames -> {
            var current = frames.toList();
            int offset = current.size() - mark.callers.size();
            if (offset < 0) return false;
            var posting = mark.callers.getFirst();
            var writing = current.get(offset);
            if (!sameMethod(posting, writing) || posting.getByteCodeIndex() == writing.getByteCodeIndex()) return false;
            for (int i = 1; i < mark.callers.size(); i++) {
                var previous = mark.callers.get(i);
                var caller = current.get(offset + i);
                if (!sameMethod(previous, caller) || previous.getByteCodeIndex() != caller.getByteCodeIndex()) return false;
            }
            return true;
        });
        return sameCall ? before : null;
    }

    public static void committedBreak(ServerLevel level, BlockPos pos, BlockState before) {
        if (level.getBlockState(pos) == before) return;
        var breaks = BREAKS.get();
        if (breaks != null) {
            breaks.remove(new Edit(level, pos));
            if (breaks.isEmpty()) BREAKS.remove();
        }
        committedEdit(level, pos, before);
    }

    // Hash the underlying terrain through seasonal snow and ice.
    private static long[] terrain(LevelChunk chunk, int minX, int minZ, int maxX, int maxZ) {
        long[] result = new long[256];
        Arrays.fill(result, 0xcbf29ce484222325L);
        var sections = chunk.getSections();
        for (int s = 0; s < sections.length; s++) {
            var section = sections[s];
            if (section.hasOnlyAir()) continue;
            for (int y = 0; y < 16; y++) for (int z = minZ; z <= maxZ; z++) for (int x = minX; x <= maxX; x++) {
                var state = section.getBlockState(x, y, z);
                if (state.isAir()) continue;
                int index = z * 16 + x;
                int height = s * 16 + y;
                if (seasonalPile(state)) {
                    var pos = chunk.getPos().getBlockAt(x, chunk.getMinBuildHeight() + height, z);
                    if (chunk.getBlockEntity(pos) instanceof PileBlockEntity pile) {
                        hashTerrain(result, index, height, pile.getInternalState());
                        var above = pile.getAboveState();
                        if (above != null) {
                            var cover = chunk.getBlockState(pos.above());
                            if (cover.isAir() || cover.is(Blocks.SNOW)) hashTerrain(result, index, height + 1, above);
                        }
                        continue;
                    }
                }
                hashTerrain(result, index, height, state);
            }
        }
        return result;
    }

    private static void hashTerrain(long[] result, int index, int height, BlockState state) {
        // TFC turns fallen leaves into humus when a natural snow pile covers them.
        if (state.is(TFCTags.Blocks.CONVERTS_TO_HUMUS))
            state = TFCBlocks.GROUNDCOVER.get(GroundcoverBlockType.HUMUS).get().defaultBlockState();
        if (state.isAir() || state.canBeReplaced() || state.is(BlockTags.LEAVES) || state.is(Blocks.SNOW) || state.is(Blocks.ICE)) return;
        result[index] ^= ((long) BuiltInRegistries.BLOCK.getKey(state.getBlock()).hashCode() << 16) ^ height;
        result[index] *= 0x100000001b3L;
    }

    private static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var breaks = BREAKS.get();
        if (breaks != null) {
            breaks.keySet().removeIf(edit -> edit.level == level);
            if (breaks.isEmpty()) BREAKS.remove();
        }
        if (level.getGameTime() % 20 != 0 || level.players().isEmpty()) return;
        var candidates = QUEUES.get(level);
        if (candidates == null) return;
        double chance = calendarChance(level);
        if (chance == 0) return; // The first calendar tick publishes the shared mob and site threshold.
        if (chance != candidates.chance) {
            candidates.chance = chance;
            candidates.ready.addAll(candidates.nextPhase);
            candidates.nextPhase.clear();
        }
        if (candidates.ready.isEmpty()) return;
        var origin = candidates.ready.removeFirst();
        LevelChunk home = level.getChunkSource().getChunkNow(origin.x, origin.z);
        if (home == null) return;
        var state = home.getData(RECORD);
        boolean wait = false;
        boolean waitForPhase = false;
        var claims = ChaosSiteClaims.get(level);
        for (var entry : home.getAllStarts().entrySet()) {
            var start = entry.getValue();
            if (!start.isValid() || !deferred(level, entry.getKey())) continue;
            var key = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(entry.getKey());
            String id = key.toString();
            if (state.contains(id)) continue;
            String family = family(key);
            if (claims.occupied(family, origin)) {
                state.putString(id, "occupied");
                home.setUnsaved(true);
                continue;
            }
            // Xoroshiro mixes the full seed. The candidate draws the same percentile on every visit and in every phase.
            long seed = level.getSeed() ^ origin.toLong() ^ (0x9e3779b97f4a7c15L * id.hashCode());
            if (chance < 1 && new XoroshiroRandomSource(seed).nextDouble() >= chance) {
                waitForPhase = true;
                continue;
            }
            var bounds = start.getBoundingBox();
            if (level.players().stream().anyMatch(p -> bounds.inflatedBy(4).isInside(p.blockPosition()))
                    || ChunkMarks.nearSite(level, bounds, CLEARANCE)) { wait = true; continue; }
            int status = inspect(level, start);
            if (status == 0) { wait = true; continue; }
            state.putString(id, status == 1 ? "placing" : "protected");
            home.setUnsaved(true);
            if (status == 1) {
                var random = RandomSource.create(level.getSeed() ^ origin.toLong() ^ id.hashCode());
                claims.claim(family, origin);
                try {
                    reserveFootprint(level, start);
                    start.placeInChunk(level, level.structureManager(), level.getChunkSource().getGenerator(), random, bounds, origin);
                    state.putString(id, "placed");
                } catch (RuntimeException error) {
                    // A partial structure must not be overprinted with fresh loot on the next visit.
                    state.putString(id, "interrupted");
                    LogUtils.getLogger().error("Could not finish deferred structure {} at {}", id, origin, error);
                }
            }
        }
        if (wait) candidates.ready.add(origin);
        else if (waitForPhase) candidates.nextPhase.add(origin);
    }

    // The server thread claims only an eligible site's pieces, before placing any blocks or loot.
    // The per-chunk bits still protect the footprint when the start chunk later unloads.
    private static void reserveFootprint(ServerLevel level, StructureStart start) {
        for (var piece : start.getPieces()) {
            var box = piece.getBoundingBox();
            for (int z = box.minZ(); z <= box.maxZ(); z++) for (int x = box.minX(); x <= box.maxX(); x++)
                protectColumn(level, x, z);
        }
    }

    // Return 0 until all intersecting chunks are naturally loaded, -1 for protected terrain, 1 for an intact site.
    private static int inspect(ServerLevel level, StructureStart start) {
        for (var piece : start.getPieces()) {
            int status = inspectPiece(level, piece.getBoundingBox());
            if (status != 1) return status;
        }
        return 1;
    }

    private static int inspectPiece(ServerLevel level, BoundingBox b) {
        // Template placement updates block shapes on both sides of its boundary.
        if (!level.hasChunksAt(b.minX() - 1, b.minZ() - 1, b.maxX() + 1, b.maxZ() + 1)) return 0;
        for (int cx = b.minX() >> 4; cx <= b.maxX() >> 4; cx++) for (int cz = b.minZ() >> 4; cz <= b.maxZ() >> 4; cz++) {
            var chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null || !level.areEntitiesLoaded(chunk.getPos().toLong())) return 0;
            if (!chunk.hasData(RECORD)) return -1;
            var record = chunk.getData(RECORD);
            // A chunk reference identifies a start, including starts whose pieces miss this site.
            for (var refs : chunk.getAllReferences().entrySet()) {
                if (deferred(level, refs.getKey())) continue;
                for (long ref : refs.getValue()) {
                    var home = level.getChunkSource().getChunkNow(ChunkPos.getX(ref), ChunkPos.getZ(ref));
                    if (home == null) return 0;
                    var other = home.getStartForStructure(refs.getKey());
                    if (other == null) continue;
                    for (var piece : other.getPieces())
                        if (piece.getBoundingBox().intersects(b.minX(), b.minZ(), b.maxX(), b.maxZ())) return -1;
                }
            }
            // Includes waystones, player storage and machines with contents.
            if (chunk.getBlockEntitiesPos().stream().anyMatch(p -> p.getX() >= b.minX() && p.getX() <= b.maxX()
                    && p.getZ() >= b.minZ() && p.getZ() <= b.maxZ()
                    && ((p.getY() >= b.minY() - 3 && p.getY() <= b.maxY() && !seasonalPile(chunk.getBlockState(p)))
                        || AncientArrays.core(chunk.getBlockState(p))))) return -1;
            ChunkPos pos = chunk.getPos();
            int minX = Math.max(0, b.minX() - pos.getMinBlockX()), minZ = Math.max(0, b.minZ() - pos.getMinBlockZ());
            int maxX = Math.min(15, b.maxX() - pos.getMinBlockX()), maxZ = Math.min(15, b.maxZ() - pos.getMinBlockZ());
            long[] edits = record.getLongArray("Edits");
            if (edits.length != 0) {
                for (int z = minZ; z <= maxZ; z++) for (int x = minX; x <= maxX; x++) {
                    int index = z * 16 + x;
                    if ((edits[index >> 6] & (1L << (index & 63))) != 0) return -1;
                }
            }
            long[] natural = record.getLongArray("Terrain");
            if (natural.length != 256) return -1;
            long[] current = terrain(chunk, minX, minZ, maxX, maxZ);
            for (int z = minZ; z <= maxZ; z++) for (int x = minX; x <= maxX; x++) {
                int index = z * 16 + x;
                if (natural[index] != current[index]) return -1;
            }
        }
        // A movable stand can postpone an otherwise intact site until its owner takes it away.
        return level.getEntitiesOfClass(ArmorStand.class, AABB.of(b).expandTowards(0, -3, 0)).isEmpty() ? 1 : 0;
    }
}
