package local.mcmod.rules;

import java.util.BitSet;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.dries007.tfc.util.data.Support;
import net.dries007.tfc.util.data.Support.SupportRange;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public final class BeamSupportQuery {
    private static final ResourceLocation IRON_BANDED_RULE =
        ResourceLocation.fromNamespaceAndPath("mc_mod_rules", "iron_banded_support_beam");
    private static final int MAX_MINING_VOLUME = 405;
    private static volatile Ranges ranges;

    public enum Probe { SUPPORTED, UNSUPPORTED, UNKNOWN }

    private record Ranges(Map<ResourceLocation, Support> definitions, SupportRange ordinary, SupportRange full,
                          Support reinforced, Predicate<BlockState> ordinaryStates, Predicate<BlockState> reinforcedStates) {}

    private BeamSupportQuery() {}

    public static void refreshRanges(SupportRange full) {
        var definitions = Support.MANAGER.getElements();
        Block ironBeam = IndustrialMaterials.IRON_BANDED_HORIZONTAL_SUPPORT.get();
        Support reinforced = definitions.get(IRON_BANDED_RULE);
        if (reinforced != null && !reinforced.ingredient().test(ironBeam)) {
            reinforced = null;
        }
        Set<Block> ordinaryBlocks = new HashSet<>();
        int horizontal = 0, up = 0, down = 0;
        for (Support rule : definitions.values()) {
            if (rule == reinforced) continue;
            rule.ingredient().all().forEach(ordinaryBlocks::add);
            horizontal = Math.max(horizontal, rule.supportHorizontal());
            up = Math.max(up, rule.supportUp());
            down = Math.max(down, rule.supportDown());
        }
        Set<Block> reinforcedBlocks = reinforced == null ? Set.of() : Set.copyOf(reinforced.ingredient().blocks());
        ranges = definitions.isEmpty() ? null : new Ranges(definitions, new SupportRange(up, down, horizontal), full,
            reinforced, state -> ordinaryBlocks.contains(state.getBlock()), state -> reinforcedBlocks.contains(state.getBlock()));
    }

    private static Ranges currentRanges() {
        Ranges current = ranges;
        return current != null && current.definitions == Support.MANAGER.getElements() ? current : null;
    }

    public static Probe probePhysical(Level level, BlockPos pos) {
        return probe(level, pos, false);
    }

    public static Probe probeForNativeQuery(Level level, BlockPos pos) {
        return probe(level, pos, true);
    }

    private static Probe probe(Level level, BlockPos target, boolean requireLoaded) {
        Ranges current = currentRanges();
        if (current == null) return Probe.UNKNOWN;
        var ordinary = expanded(target, target, current.ordinary);
        var full = current.reinforced == null ? ordinary : expanded(target, target, current.full);
        ChunkSource chunks = level.getChunkSource();
        if (requireLoaded && !allLoaded(chunks, full)) return Probe.UNKNOWN;
        if (scan(level, ordinary, current.ordinaryStates, (pos, state) -> {
            Support rule = Support.get(state);
            return rule != null && rule != current.reinforced && rule.canSupport(pos, target);
        }) || (current.reinforced != null && scan(level, full, current.reinforcedStates,
                (pos, state) -> Support.get(state) == current.reinforced && current.reinforced.canSupport(pos, target)))) {
            return Probe.SUPPORTED;
        }
        return requireLoaded || allLoaded(chunks, full) ? Probe.UNSUPPORTED : Probe.UNKNOWN;
    }

    public static Batch miningBatch(Level level, BlockPos min, BlockPos max) {
        Ranges current = currentRanges();
        if (current == null || current.reinforced == null) return null;
        long width = (long)max.getX() - min.getX() + 1;
        long height = (long)max.getY() - min.getY() + 1;
        long depth = (long)max.getZ() - min.getZ() + 1;
        if (width > MAX_MINING_VOLUME || height > MAX_MINING_VOLUME || depth > MAX_MINING_VOLUME
                || width * height * depth > MAX_MINING_VOLUME) return null;
        var full = expanded(min, max, current.full);
        if (!allLoaded(level.getChunkSource(), full)) return null;
        return new Batch(level, current, min, max, full, (int)width, (int)height, (int)depth);
    }

    public static final class Batch {
        private final Level level;
        private final Ranges ranges;
        private final BlockPos min, max;
        private final BoundingBox full;
        private final int width, depth, volume;

        private Batch(Level level, Ranges ranges, BlockPos min, BlockPos max, BoundingBox full,
                      int width, int height, int depth) {
            this.level = level;
            this.ranges = ranges;
            this.min = min;
            this.max = max;
            this.full = full;
            this.width = width;
            this.depth = depth;
            this.volume = width * height * depth;
        }

        public Iterable<BlockPos> ordinaryArea() {
            var ordinary = ranges.ordinary;
            // Batch coverage extends from each beam. Clamp asymmetric datapack rules to TFC's original search box.
            int below = Math.min(ordinary.up(), ranges.full.down());
            int above = Math.min(ordinary.down(), ranges.full.up());
            int horizontal = ordinary.horizontal();
            return BlockPos.betweenClosed(min.offset(-horizontal, -below, -horizontal),
                max.offset(horizontal, above, horizontal));
        }

        public boolean defers(Support rule) {
            return rule == ranges.reinforced;
        }

        public void removeReinforcedCoverage(Set<BlockPos> unsupported) {
            if (unsupported.isEmpty()) return;
            var covered = new BitSet(volume);
            scan(level, full, ranges.reinforcedStates, (pos, state) -> {
                if (!defers(Support.get(state))) return false;
                markCoverage(covered, pos, ranges.reinforced);
                return false;
            });
            if (!covered.isEmpty()) unsupported.removeIf(pos -> covered.get(index(pos.getX(), pos.getY(), pos.getZ())));
        }

        private void markCoverage(BitSet covered, BlockPos beam, Support rule) {
            // Intersect Support.getSupportedArea with the query before writing any bits.
            int x0 = Math.max(min.getX(), beam.getX() - rule.supportHorizontal());
            int x1 = Math.min(max.getX(), beam.getX() + rule.supportHorizontal());
            if (x0 > x1) return;
            int y0 = Math.max(min.getY(), beam.getY() - rule.supportDown());
            int y1 = Math.min(max.getY(), beam.getY() + rule.supportUp());
            int z0 = Math.max(min.getZ(), beam.getZ() - rule.supportHorizontal());
            int z1 = Math.min(max.getZ(), beam.getZ() + rule.supportHorizontal());
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    int start = index(x0, y, z);
                    covered.set(start, start + x1 - x0 + 1);
                }
            }
        }

        private int index(int x, int y, int z) {
            return ((y - min.getY()) * depth + z - min.getZ()) * width + x - min.getX();
        }
    }

    private static BoundingBox expanded(BlockPos min, BlockPos max, SupportRange range) {
        int horizontal = range.horizontal();
        return new BoundingBox(min.getX() - horizontal, min.getY() - range.down(), min.getZ() - horizontal,
            max.getX() + horizontal, max.getY() + range.up(), max.getZ() + horizontal);
    }

    private static boolean allLoaded(ChunkSource chunks, BoundingBox box) {
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                if (chunks.getChunkNow(cx, cz) == null) return false;
            }
        }
        return true;
    }

    private static boolean scan(Level level, BoundingBox box, Predicate<BlockState> candidate,
                                BiPredicate<BlockPos, BlockState> visit) {
        int minY = Math.max(box.minY(), level.getMinBuildHeight());
        int maxY = Math.min(box.maxY(), level.getMaxBuildHeight() - 1);
        if (minY > maxY) return false;
        ChunkSource chunks = level.getChunkSource();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            int x0 = Math.max(box.minX(), cx << 4), x1 = Math.min(box.maxX(), (cx << 4) + 15);
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                var chunk = chunks.getChunkNow(cx, cz);
                if (chunk == null) continue;
                int z0 = Math.max(box.minZ(), cz << 4), z1 = Math.min(box.maxZ(), (cz << 4) + 15);
                for (int cy = minY >> 4; cy <= maxY >> 4; cy++) {
                    var section = chunk.getSection(chunk.getSectionIndexFromSectionY(cy));
                    if (!section.maybeHas(candidate)) continue;
                    int y0 = Math.max(minY, cy << 4), y1 = Math.min(maxY, (cy << 4) + 15);
                    for (BlockPos pos : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) {
                        BlockState state = section.getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
                        if (candidate.test(state) && visit.test(pos, state)) return true;
                    }
                }
            }
        }
        return false;
    }
}
