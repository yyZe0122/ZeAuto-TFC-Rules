package local.mcmod.rules;

import it.ramp.create_quarry.content.quarry.QuarryArea;
import it.ramp.create_quarry.content.quarry.QuarryBlockEntity;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.dries007.tfc.common.blocks.rock.RockSpikeBlock;
import net.dries007.tfc.common.recipes.CollapseRecipe;
import net.dries007.tfc.common.recipes.LandslideRecipe;
import net.dries007.tfc.util.tracker.WorldTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Dimension-local, persistent bracing; a block entity unloading is not a dismantle. */
public final class QuarrySupports extends SavedData {
    private static final Factory<QuarrySupports> FACTORY = new Factory<>(QuarrySupports::new, QuarrySupports::load, null);
    private final Map<Long, Site> byMachine = new HashMap<>();
    private final Map<Long, List<Site>> byChunk = new HashMap<>();
    private final ArrayDeque<Removal> pending = new ArrayDeque<>();

    public static QuarrySupports get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "mc_mod_quarry_supports");
    }

    private static final class Site {
        final long machine;
        final int x0, x1, z0, z1, top;
        int bottom;
        int temporaryBottom = Integer.MAX_VALUE;

        Site(long machine, int x0, int x1, int z0, int z1, int top, int bottom) {
            this.machine = machine;
            this.x0 = x0; this.x1 = x1; this.z0 = z0; this.z1 = z1;
            this.top = top; this.bottom = bottom;
        }

        boolean matches(QuarryArea a) {
            return x0 == a.minX - 1 && x1 == a.maxX + 1 && z0 == a.minZ - 1 && z1 == a.maxZ + 1 && top == a.quarryTopY + 1;
        }

        boolean contains(BlockPos p) {
            return p.getX() >= x0 && p.getX() <= x1 && p.getZ() >= z0 && p.getZ() <= z1
                && p.getY() >= Math.min(bottom, temporaryBottom) && p.getY() <= top;
        }

        boolean boundary(int x, int y, int z) {
            // Include both the retaining wall and the cut next to it, including a partly finished bottom layer.
            return x <= x0 + 1 || x >= x1 - 1 || z <= z0 + 1 || z >= z1 - 1 || y >= top - 1 || y <= bottom + 1;
        }

        CompoundTag save() {
            var tag = new CompoundTag();
            tag.putLong("Machine", machine);
            tag.putIntArray("Bounds", new int[]{x0, x1, z0, z1, top, bottom});
            return tag;
        }

        static Site load(CompoundTag tag) {
            int[] a = tag.getIntArray("Bounds");
            return new Site(tag.getLong("Machine"), a[0], a[1], a[2], a[3], a[4], a[5]);
        }
    }

    public boolean holds(BlockPos pos) {
        List<Site> sites = byChunk.get(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
        if (sites == null) return false;
        for (Site site : sites)
            if (site.contains(pos)) return true;
        return false;
    }

    private void add(Site site) {
        byMachine.put(site.machine, site);
        for (int x = site.x0 >> 4; x <= site.x1 >> 4; x++) {
            for (int z = site.z0 >> 4; z <= site.z1 >> 4; z++) {
                byChunk.computeIfAbsent(ChunkPos.asLong(x, z), ignored -> new ArrayList<>()).add(site);
            }
        }
    }

    public boolean relink(QuarryBlockEntity machine, QuarryDrill slot) {
        var area = machine.getArea();
        var pos = machine.getBlockPos();
        Site old = byMachine.get(pos.asLong());
        if (old != null && old.matches(area)) return false;
        if (old != null) remove(pos);
        add(new Site(pos.asLong(), area.minX - 1, area.maxX + 1, area.minZ - 1, area.maxZ + 1,
            area.quarryTopY + 1, area.quarryTopY - 1));
        slot.supported = true;
        machine.setChanged();
        machine.sendData();
        setDirty();
        return old != null;
    }

    public boolean setBlockBraced(QuarryBlockEntity machine, BlockPos pos, BooleanSupplier setBlock) {
        long key = machine.getBlockPos().asLong();
        var site = byMachine.get(key);
        if (site == null || !site.matches(machine.getArea())) {
            relink(machine, QuarryDrill.on(machine));
            site = byMachine.get(key);
        }
        int previous = site.temporaryBottom;
        site.temporaryBottom = Math.min(previous, pos.getY() - 1);
        boolean changed;
        try {
            changed = setBlock.getAsBoolean();
        } finally {
            site.temporaryBottom = previous;
        }
        if (changed && byMachine.get(key) == site) advance(site, pos.getY());
        return changed;
    }

    private void advance(Site site, int y) {
        if (site.bottom > y - 1) {
            site.bottom = y - 1;
            setDirty();
        }
    }

    public void remove(BlockPos machine) {
        Site site = byMachine.remove(machine.asLong());
        if (site == null) return;
        for (int cx = site.x0 >> 4; cx <= site.x1 >> 4; cx++) {
            for (int cz = site.z0 >> 4; cz <= site.z1 >> 4; cz++) {
                long key = ChunkPos.asLong(cx, cz);
                List<Site> list = byChunk.get(key);
                list.remove(site);
                if (list.isEmpty()) byChunk.remove(key);
                pending.addLast(new Removal(site, cx, cz, 0));
            }
        }
        setDirty();
    }

    /** Work in small, disjoint cells. Give the native collapse roll one opportunity per exposed cell. */
    private static final class Removal {
        final Site site;
        final int cx, cz;
        private final ArrayDeque<Integer> deferredCells = new ArrayDeque<>();
        int cursor;
        Removal(Site site, int cx, int cz, int cursor) {
            this.site = site; this.cx = cx; this.cz = cz; this.cursor = cursor;
        }

        boolean step(ServerLevel level, QuarrySupports supports) {
            var chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) return false;

            boolean canRetry = !deferredCells.isEmpty();
            boolean terrainChecked = false;
            boolean scanned = !scanFinished();
            if (scanned) {
                BlockPos origin = cellOrigin(cursor);
                int x = origin.getX(), y = origin.getY(), z = origin.getZ();
                if (x <= site.x1 && x + 3 >= site.x0 && z <= site.z1 && z + 3 >= site.z0) {
                    inspectSpikes(level, supports, chunk, x, y, z);
                    if (site.boundary(x, y, z) || site.boundary(x + 3, y - 3, z + 3)) {
                        terrainChecked = inspectBoundaryIfLoaded(level, supports, origin);
                        if (!terrainChecked) deferredCells.addLast(cursor);
                    }
                }
                cursor++;
            }

            // Keep the terrain budget at one cell per step and rotate blocked cells behind their neighbours.
            if (terrainChecked || !canRetry) return scanned;
            int deferred = deferredCells.removeFirst();
            if (inspectBoundaryIfLoaded(level, supports, cellOrigin(deferred))) return true;
            deferredCells.addLast(deferred);
            return scanned;
        }

        private BlockPos cellOrigin(int cell) {
            return new BlockPos((cx << 4) + (cell % 4) * 4, site.top - (cell / 16) * 4,
                (cz << 4) + ((cell / 4) % 4) * 4);
        }

        private boolean inspectBoundaryIfLoaded(ServerLevel level, QuarrySupports supports, BlockPos origin) {
            // The TFC collapse search itself requires a loaded 32-block neighbourhood.
            if (!level.isAreaLoaded(origin.offset(1, -1, 1), 35)) return false;
            int x = origin.getX(), y = origin.getY(), z = origin.getZ();
            BlockPos trigger = null;
            for (BlockPos p : BlockPos.betweenClosed(
                    Math.max(site.x0, x), Math.max(site.bottom, y - 3), Math.max(site.z0, z),
                    Math.min(site.x1, x + 3), y, Math.min(site.z1, z + 3))) {
                if (level.isOutsideBuildHeight(p)) continue;
                var state = level.getBlockState(p);
                if (state.isAir() || supports.holds(p)) continue;
                if (!site.boundary(p.getX(), p.getY(), p.getZ())) continue;
                if (LandslideRecipe.canLandslide(state)) {
                    boolean exposed = false;
                    for (Direction d : Direction.values()) {
                        if (!level.getBlockState(p.relative(d)).isCollisionShapeFullBlock(level, p.relative(d))) {
                            exposed = true;
                            break;
                        }
                    }
                    if (exposed) WorldTracker.get(level).addLandslidePos(p.immutable());
                }
                if (trigger == null && CollapseRecipe.canStartCollapse(level, p)) trigger = p.below();
            }
            if (trigger != null) CollapseRecipe.tryTriggerCollapse(level, trigger);
            return true;
        }

        private void inspectSpikes(ServerLevel level, QuarrySupports supports, LevelChunk chunk, int x, int y, int z) {
            int minY = Math.max(Math.max(site.bottom, y - 3), level.getMinBuildHeight());
            int maxY = Math.min(y, level.getMaxBuildHeight() - 1);
            if (minY > maxY) return;
            for (int cy = minY >> 4; cy <= maxY >> 4; cy++) {
                var section = chunk.getSection(chunk.getSectionIndexFromSectionY(cy));
                if (!section.maybeHas(state -> state.getBlock() instanceof RockSpikeBlock)) continue;
                for (BlockPos p : BlockPos.betweenClosed(
                        Math.max(site.x0, x), Math.max(minY, cy << 4), Math.max(site.z0, z),
                        Math.min(site.x1, x + 3), Math.min(maxY, (cy << 4) + 15), Math.min(site.z1, z + 3))) {
                    var state = chunk.getBlockState(p);
                    if (state.getBlock() instanceof RockSpikeBlock && !supports.holds(p))
                        level.scheduleTick(p.immutable(), state.getBlock(), 1);
                }
            }
        }

        private boolean scanFinished() { return site.top - (cursor / 16) * 4 < site.bottom; }

        boolean finished() { return scanFinished() && deferredCells.isEmpty(); }

        CompoundTag save() {
            CompoundTag tag = site.save();
            tag.putInt("ChunkX", cx); tag.putInt("ChunkZ", cz); tag.putInt("Cell", cursor);
            if (!deferredCells.isEmpty()) tag.putIntArray("DeferredCells", deferredCells.stream().mapToInt(Integer::intValue).toArray());
            return tag;
        }

        static Removal load(CompoundTag tag) {
            var job = new Removal(Site.load(tag), tag.getInt("ChunkX"), tag.getInt("ChunkZ"), tag.getInt("Cell"));
            for (int cell : tag.getIntArray("DeferredCells")) job.deferredCells.addLast(cell);
            return job;
        }
    }

    static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        QuarryFluidDelivery.tick(level);
        var supports = get(level);
        int count = Math.min(4, supports.pending.size());
        for (int i = 0; i < count; i++) {
            var job = supports.pending.removeFirst();
            if (job.step(level, supports)) supports.setDirty();
            if (!job.finished()) supports.pending.addLast(job);
        }
    }

    private static QuarrySupports load(CompoundTag nbt, HolderLookup.Provider registries) {
        var data = new QuarrySupports();
        for (Tag t : nbt.getList("Sites", Tag.TAG_COMPOUND)) data.add(Site.load((CompoundTag) t));
        for (Tag t : nbt.getList("Released", Tag.TAG_COMPOUND)) data.pending.addLast(Removal.load((CompoundTag) t));
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag nbt, HolderLookup.Provider registries) {
        var sites = new ListTag();
        byMachine.values().forEach(site -> sites.add(site.save()));
        var jobs = new ListTag();
        pending.forEach(job -> jobs.add(job.save()));
        nbt.put("Sites", sites);
        nbt.put("Released", jobs);
        return nbt;
    }
}
