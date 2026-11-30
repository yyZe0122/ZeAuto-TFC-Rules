package local.mcmod.rules;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

final class GarrisonSite {
    record Kind(CompoundTag data, int weight, boolean siteEncounter) {}
    record Source(BlockPos pos, int seats, List<Kind> kinds, boolean trial, boolean area, boolean mixed) {
        Source(BlockPos pos, int seats, List<Kind> kinds, boolean trial, boolean area) {
            this(pos,seats,kinds,trial,area,false);
        }
        Kind choose(RandomSource random) {
            int draw = random.nextInt(kinds.stream().mapToInt(Kind::weight).sum());
            for (Kind k : kinds) if ((draw -= k.weight) < 0) return k;
            throw new IllegalStateException("Invalid garrison spawn weights");
        }
        CompoundTag save() {
            var tag = new CompoundTag();
            tag.putLong("Position", pos.asLong()); tag.putInt("Seats", seats); tag.putBoolean("Trial", trial); tag.putBoolean("Area", area);
            tag.putBoolean("Mixed", mixed);
            var list = new ListTag();
            for (var k : kinds) {
                var entry = new CompoundTag(); entry.put("Entity", k.data); entry.putInt("Weight", k.weight);
                entry.putBoolean("SiteEncounter", k.siteEncounter); list.add(entry);
            }
            tag.put("Kinds", list); return tag;
        }
        static Source load(CompoundTag tag) {
            List<Kind> kinds = new ArrayList<>();
            for (var raw : tag.getList("Kinds", Tag.TAG_COMPOUND)) {
                var e = (CompoundTag)raw; kinds.add(new Kind(e.getCompound("Entity"), e.getInt("Weight"), e.getBoolean("SiteEncounter")));
            }
            return new Source(BlockPos.of(tag.getLong("Position")), tag.getInt("Seats"), kinds, tag.getBoolean("Trial"), tag.getBoolean("Area"), tag.getBoolean("Mixed"));
        }
    }

    final String id, structure;
    final BoundingBox bounds;
    final Map<String,Source> sources = new HashMap<>();
    final Map<UUID,String> live = new HashMap<>();
    final Map<String,Integer> trialReserve = new HashMap<>();
    final Long2ObjectOpenHashMap<Block> original = new Long2ObjectOpenHashMap<>();
    final Long2ObjectOpenHashMap<LongOpenHashSet> byChunk = new Long2ObjectOpenHashMap<>();
    final LongOpenHashSet cages = new LongOpenHashSet();
    final LongOpenHashSet missing = new LongOpenHashSet(), pending = new LongOpenHashSet();
    final LongOpenHashSet retiredCages = new LongOpenHashSet();
    int base, credit, initialPosts;
    long since, lastCombat = -1000;
    boolean cleared, rewarded;

    GarrisonSite(String id, String structure, BoundingBox box, long now) {
        this.id = id; this.structure = structure; this.bounds = box; since = now;
    }
    private int cap(long tick) {
        return base + (int)((base * (tick < 180 * EncounterCalendar.DAY ? 1L : 3L) + 3) / 4);
    }
    int occupied() { return live.size() + trialReserve.values().stream().mapToInt(Integer::intValue).sum(); }
    private void original(long pos, Block block) {
        if (original.put(pos,block) == null) {
            long chunk = net.minecraft.world.level.ChunkPos.asLong(BlockPos.of(pos));
            byChunk.computeIfAbsent(chunk, k -> new LongOpenHashSet()).add(pos);
        }
    }
    private void accrue(long end, int cap) {
        int open = Math.max(0, cap - occupied());
        if (open <= credit) { credit = open; since = end; return; }
        long days = (end - since) / EncounterCalendar.DAY;
        int grant = (int)Math.min(days, open - credit);
        credit += grant;
        since = credit == open ? end : since + grant * EncounterCalendar.DAY;
    }
    void advance(long now) {
        if (cleared || now < since) return;
        long boundary = 180 * EncounterCalendar.DAY;
        if (since < boundary && now >= boundary) accrue(boundary, cap(boundary - 1));
        accrue(now, cap(now));
    }
    void merge(GarrisonCapture part, long now) {
        advance(now);
        int before = cap(now), occupiedBefore = occupied();
        for (var entry : part.sources.entrySet()) {
            if (sources.putIfAbsent(entry.getKey(), entry.getValue()) != null) continue;
            base += entry.getValue().seats();
            if (entry.getKey().startsWith("cage:")) cages.add(entry.getValue().pos().asLong());
            if (entry.getValue().trial()) trialReserve.put(entry.getKey(), entry.getValue().seats());
        }
        live.putAll(part.guards);
        if (!cleared) {
            part.original.long2ObjectEntrySet().fastForEach(e -> original(e.getLongKey(),e.getValue()));
            // Only initial positions added by this newly generated part are immediately funded.
            int fresh = Math.max(0,cap(now) - before - (occupied() - occupiedBefore));
            credit = Math.clamp(credit + fresh, 0, Math.max(0, cap(now) - occupied()));
            initialPosts = Math.min(credit,initialPosts + fresh);
        }
        pending.removeAll(part.finished);
    }
    boolean updateMissing(long pos, Block installed) {
        Block block = original.get(pos);
        if (cleared || block == null) return false;
        return block == installed ? missing.remove(pos) : missing.add(pos);
    }
    void checkCleared() {
        if (base > 0 && pending.isEmpty() && !original.isEmpty() && (long)missing.size() * 2 >= original.size()) {
            cleared = true; credit = 0; initialPosts = 0; trialReserve.clear(); original.clear(); byChunk.clear(); missing.clear();
        }
    }
    CompoundTag save() {
        var t = new CompoundTag(); t.putString("Id", id); t.putString("Structure", structure);
        t.putIntArray("Bounds", new int[]{bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ()});
        t.putBoolean("Cleared", cleared); t.putInt("Credit", credit); t.putLong("Since", since); t.putLong("Combat", lastCombat);
        t.putBoolean("Rewarded", rewarded);
        t.putInt("InitialPosts",initialPosts); t.putLongArray("RetiredCages",retiredCages.toLongArray());
        t.putLongArray("Missing", missing.toLongArray()); t.putLongArray("Pending", pending.toLongArray());
        var sourceTag = new CompoundTag(); sources.forEach((key,s) -> sourceTag.put(key,s.save())); t.put("Sources",sourceTag);
        var members = new CompoundTag(); live.forEach((key,val) -> members.putString(key.toString(),val)); t.put("Live",members);
        var reserve = new CompoundTag(); trialReserve.forEach(reserve::putInt); t.put("TrialReserve", reserve);
        Map<Block,LongOpenHashSet> palette = new HashMap<>();
        original.long2ObjectEntrySet().fastForEach(e -> palette.computeIfAbsent(e.getValue(), k -> new LongOpenHashSet()).add(e.getLongKey()));
        var positions = new CompoundTag();
        palette.forEach((block, points) -> positions.putLongArray(BuiltInRegistries.BLOCK.getKey(block).toString(), points.toLongArray()));
        t.put("StructureBlocks", positions);
        return t;
    }
    static GarrisonSite load(CompoundTag t) {
        int[] b = t.getIntArray("Bounds");
        var site = new GarrisonSite(t.getString("Id"),t.getString("Structure"),new BoundingBox(b[0],b[1],b[2],b[3],b[4],b[5]),t.getLong("Since"));
        site.credit = t.getInt("Credit"); site.lastCombat = t.getLong("Combat"); site.cleared = t.getBoolean("Cleared");
        site.rewarded = t.getBoolean("Rewarded");
        site.initialPosts = t.getInt("InitialPosts");
        for (long pos : t.getLongArray("RetiredCages")) site.retiredCages.add(pos);
        for (long pos : t.getLongArray("Missing")) site.missing.add(pos);
        for (long pos : t.getLongArray("Pending")) site.pending.add(pos);
        var src = t.getCompound("Sources");
        for (String key : src.getAllKeys()) {
            var s = Source.load(src.getCompound(key)); site.sources.put(key,s); site.base += s.seats();
            if (key.startsWith("cage:")) site.cages.add(s.pos().asLong());
        }
        var members = t.getCompound("Live");
        for (String uuid : members.getAllKeys()) site.live.put(UUID.fromString(uuid),members.getString(uuid));
        var reserve = t.getCompound("TrialReserve");
        for (String key : reserve.getAllKeys()) site.trialReserve.put(key,reserve.getInt(key));
        var palette = t.getCompound("StructureBlocks");
        for (String key : palette.getAllKeys()) {
            var block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(key));
            for (long pos : palette.getLongArray(key)) site.original(pos,block);
        }
        return site;
    }
}
