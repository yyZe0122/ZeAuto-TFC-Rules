package local.mcmod.rules;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.StructureSpawnOverride;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

public final class Garrisons extends SavedData {
    public static final String MEMBER = "mc_mod_garrison", HOME = "mc_mod_garrison_dimension";
    public static final String REINFORCEMENT = "mc_mod_garrison_reinforcement";
    private static final String DEPARTED_POST = "mc_mod_departed_garrison_post";
    private static final Factory<Garrisons> FACTORY = new Factory<>(Garrisons::new, Garrisons::load, null);
    private final Map<String,GarrisonSite> sites = new HashMap<>();
    private final Long2ObjectOpenHashMap<List<GarrisonSite>> chunks = new Long2ObjectOpenHashMap<>();
    private Long2ObjectOpenHashMap<Long2ObjectOpenHashMap<Block>> pendingBlocks = new Long2ObjectOpenHashMap<>();
    private Set<GarrisonSite> pendingClearance = new HashSet<>();

    static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Garrisons::tick);
        NeoForge.EVENT_BUS.addListener(Garrisons::damage);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Garrisons::departed);
        NeoForge.EVENT_BUS.addListener(Garrisons::converted);
        NeoForge.EVENT_BUS.addListener(Garrisons::loaded);
        NeoForge.EVENT_BUS.addListener(Garrisons::unloaded);
        NeoForge.EVENT_BUS.addListener(Garrisons::stopping);
    }
    static Garrisons get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "mc_mod_garrisons");
    }
    private void index(GarrisonSite s, boolean add) {
        var b = s.bounds;
        for (int x = b.minX() >> 4; x <= b.maxX() >> 4; x++) for (int z = b.minZ() >> 4; z <= b.maxZ() >> 4; z++) {
            long k = ChunkPos.asLong(x,z);
            if (add) chunks.computeIfAbsent(k, unused -> new ArrayList<>()).add(s);
            else {
                var list = chunks.get(k); list.remove(s);
                if (list.isEmpty()) chunks.remove(k);
            }
        }
    }
    void merge(ServerLevel level, GarrisonCapture capture) {
        long now = EncounterCalendar.ticks(level);
        GarrisonSite site = sites.get(capture.id);
        if (site == null) {
            if (capture.sources.isEmpty() && capture.expected.equals(capture.finished)) return;
            site = new GarrisonSite(capture.id,capture.structure,capture.box,now);
            site.pending.addAll(capture.expected);
            sites.put(site.id,site); index(site,true);
        }
        else if (capture.finished.longStream().noneMatch(site.pending::contains)) return;
        site.merge(capture, now);
        // A complete peaceful structure has no roster, damage monitor or permanent storage cost.
        if (site.pending.isEmpty()) {
            if (site.base == 0) {
                sites.remove(site.id); index(site,false);
            } else if (!site.cleared) {
                pendingClearance.add(site);
            }
        }
        setDirty();
    }

    static void mark(Mob mob, String id, ServerLevel home) {
        mob.setPersistenceRequired();
        mob.getPersistentData().putString(MEMBER,id);
        mob.getPersistentData().putString(HOME, home.dimension().location().toString());
    }
    private static ServerLevel home(Mob mob) {
        String key = mob.getPersistentData().getString(HOME);
        return key.isEmpty() ? null : mob.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(key)));
    }
    static boolean highTierPost(Mob mob) {
        var level = home(mob);
        if (level == null) return false;
        var site = get(level).sites.get(mob.getPersistentData().getString(MEMBER));
        return site != null && switch (site.structure) {
            case "born_in_chaos_v1:dark_tower_plain", "born_in_chaos_v1:dark_tower_forest", "born_in_chaos_v1:dark_tower_taiga", "born_in_chaos_v1:firewell" -> true;
            default -> false;
        };
    }
    private static void departed(EntityLeaveLevelEvent e) {
        if (!(e.getLevel() instanceof ServerLevel) || !(e.getEntity() instanceof Mob mob)) return;
        var reason = mob.getRemovalReason();
        if (reason != Entity.RemovalReason.KILLED && reason != Entity.RemovalReason.DISCARDED) return;
        var level = home(mob);
        if (level == null) return;
        var roster = get(level); var s = roster.sites.get(mob.getPersistentData().getString(MEMBER));
        if (s != null && s.live.containsKey(mob.getUUID())) {
            s.advance(EncounterCalendar.ticks(level));
            String post = s.live.remove(mob.getUUID());
            if (reason == Entity.RemovalReason.DISCARDED) mob.getPersistentData().putString(DEPARTED_POST,post);
            roster.setDirty();
        }
    }
    private static void converted(LivingConversionEvent.Post e) {
        if (!(e.getEntity() instanceof Mob from) || !(e.getOutcome() instanceof Mob to) || !(from.level() instanceof ServerLevel)) return;
        var level = home(from);
        if (level == null) return;
        var roster = get(level); var s = roster.sites.get(from.getPersistentData().getString(MEMBER));
        if (s == null) return;
        var source = s.live.remove(from.getUUID());
        if (source == null && from.getPersistentData().contains(DEPARTED_POST)) source = from.getPersistentData().getString(DEPARTED_POST);
        if (source != null && NaturalEnemies.active(to.getType()) && !CombatMobs.unique(to.getType())) {
            if (from.getPersistentData().getBoolean(REINFORCEMENT)) to.getPersistentData().putBoolean(REINFORCEMENT,true);
            mark(to,s.id,level); s.live.put(to.getUUID(),source);
        }
        roster.setDirty();
    }
    private static void damage(LivingDamageEvent.Post e) {
        if (!(e.getEntity().level() instanceof ServerLevel)) return;
        if (e.getEntity() instanceof Player && e.getSource().getEntity() instanceof Mob mob) combat(mob);
        if (e.getEntity() instanceof Mob mob && e.getSource().getEntity() instanceof Player) combat(mob);
    }
    private static void combat(Mob mob) {
        var level = home(mob);
        if (level == null) return;
        var roster = get(level); var s = roster.sites.get(mob.getPersistentData().getString(MEMBER));
        if (s != null) { s.lastCombat = level.getGameTime(); roster.setDirty(); }
    }
    private static boolean engaged(ServerLevel level, GarrisonSite s) {
        if (level.getGameTime() - s.lastCombat < 300) return true;
        for (UUID u : s.live.keySet()) if (level.getEntity(u) instanceof Mob m && m.getTarget() instanceof Player p && p.isAlive()) {
            s.lastCombat = level.getGameTime(); return true;
        }
        return false;
    }
    private static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var data = get(level);
        data.settle(level);
        if (level.players().isEmpty() || level.getGameTime() % 40 != 0 || level.getDifficulty() == Difficulty.PEACEFUL) return;
        Set<GarrisonSite> near = new HashSet<>();
        for (var p : level.players()) {
            if (p.isSpectator()) continue;
            var c = p.chunkPosition();
            for (int x = c.x - 4; x <= c.x + 4; x++) for (int z = c.z - 4; z <= c.z + 4; z++) {
                var list = data.chunks.get(ChunkPos.asLong(x,z)); if (list != null) near.addAll(list);
            }
        }
        long now = EncounterCalendar.ticks(level);
        for (var s : near) {
            if (s.cleared || s.base == 0) continue;
            int before = s.credit;
            s.advance(now);
            if (before != s.credit) data.setDirty();
            if (s.initialPosts > 0) {
                int batch = Math.min(6,Math.min(s.initialPosts,s.credit));
                for (int i = 0; i < batch; i++) {
                    int credit = s.credit;
                    data.reinforce(level,s);
                    if (s.credit == credit) break;
                    s.initialPosts--;
                }
            } else if (s.credit > 0 && !engaged(level,s)) data.reinforce(level,s);
        }
    }
    private void reinforce(ServerLevel level, GarrisonSite s) {
        // Prefer the most depleted native source, so an emptied elite post and a room spawner
        // both recover their original composition. Break ties randomly, including bonus seats.
        var liveBySource = new HashMap<>(s.trialReserve);
        s.live.values().forEach(k -> liveBySource.merge(k,1,Integer::sum));
        String chosen = null;
        double best = Double.MAX_VALUE;
        for (var entry : s.sources.entrySet()) {
            var source = entry.getValue();
            if (!source.area() && !level.areEntitiesLoaded(new ChunkPos(source.pos()).toLong())) continue;
            double filled = (liveBySource.getOrDefault(entry.getKey(),0) + level.random.nextDouble() * .25) / source.seats();
            if (filled < best) { best = filled; chosen = entry.getKey(); }
        }
        if (chosen == null) return;
        var source = s.sources.get(chosen);
        var kind = source.choose(level.random);
        CompoundTag spec = kind.data();
        var type = EntityType.byString(spec.getString("id")).orElse(null);
        if (type == null || !(type.create(level) instanceof Mob mob)) return;
        for (int i = 0; i < 32; i++) {
            BlockPos pos = source.pos();
            if (source.area()) {
                var b = s.bounds;
                pos = new BlockPos(level.random.nextIntBetweenInclusive(b.minX(), b.maxX()),
                    level.random.nextIntBetweenInclusive(b.minY(), b.maxY()), level.random.nextIntBetweenInclusive(b.minZ(), b.maxZ()));
            } else if (i != 0) pos = pos.offset(level.random.nextIntBetweenInclusive(-5,5),
                level.random.nextIntBetweenInclusive(-3,3),level.random.nextIntBetweenInclusive(-5,5));
            if (!s.bounds.isInside(pos) || !level.areEntitiesLoaded(new ChunkPos(pos).toLong()) || !level.getWorldBorder().isWithinBounds(pos)) continue;
            if (source.area()) {
                var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ResourceLocation.parse(s.structure));
                var rule = structure.spawnOverrides().get(type.getCategory());
                if (rule != null && rule.boundingBox() == StructureSpawnOverride.BoundingBoxType.PIECE
                        && !level.structureManager().getStructureWithPieceAt(pos,structure).isValid()) continue;
            }
            var below = pos.below();
            boolean water = SpawnPlacements.getPlacementType(type) == SpawnPlacementTypes.IN_WATER || type == EntityType.GUARDIAN;
            if (water ? !level.getFluidState(pos).is(FluidTags.WATER) : !level.getFluidState(pos).isEmpty()
                    || !(mob instanceof FlyingMob) && !level.getBlockState(below).isFaceSturdy(level,below,Direction.UP)) continue;
            mob.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,level.random.nextFloat()*360,0);
            if (!level.noCollision(mob) || level.hasNearbyAlivePlayer(mob.getX(),mob.getY(),mob.getZ(),2)) continue;
            var uuid = mob.getUUID();
            net.neoforged.neoforge.event.EventHooks.finalizeMobSpawn(mob,level,level.getCurrentDifficultyAt(pos),MobSpawnType.STRUCTURE,null);
            if (mob.isSpawnCancelled()) return;
            if (spec.size() > 1) {
                // Overlay authored variants/equipment on a freshly initialized entity; source UUID and
                // player-acquired equipment never participate in a replacement.
                var nbt = mob.saveWithoutId(new CompoundTag()); nbt.merge(spec); mob.load(nbt); mob.setUUID(uuid);
                mob.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,mob.getYRot(),0); mob.setHealth(mob.getMaxHealth());
            }
            if (kind.siteEncounter()) mob.getPersistentData().putBoolean(CombatMobs.SITE,true);
            if (s.initialPosts == 0) mob.getPersistentData().putBoolean(REINFORCEMENT,true);
            mark(mob,s.id,level);
            if (level.addFreshEntity(mob)) { s.live.put(mob.getUUID(),chosen); s.credit--; setDirty(); }
            return;
        }
    }
    public static void changed(ServerLevel level, BlockPos pos) {
        var data = get(level);
        long chunk = ChunkPos.asLong(pos), point = pos.asLong();
        var list = data.chunks.get(chunk);
        if (list == null) return;
        for (var s : list) {
            if (s.original.containsKey(point) || s.cages.contains(point) && !s.retiredCages.contains(point)) {
                data.queueBlock(chunk, point);
                return;
            }
        }
    }

    private void queueBlock(long chunk, long pos) {
        var queued = pendingBlocks.computeIfAbsent(chunk, unused -> new Long2ObjectOpenHashMap<>());
        if (queued.containsKey(pos) && queued.get(pos) == null) return;
        queued.put(pos, null);
        setDirty();
    }

    private void settle(ServerLevel level) {
        if ((pendingBlocks.isEmpty() && pendingClearance.isEmpty()) || ChaosSites.placementInProgress(level)) return;
        var blocks = pendingBlocks;
        var clearance = pendingClearance;
        pendingBlocks = new Long2ObjectOpenHashMap<>();
        pendingClearance = new HashSet<>();
        var unread = new HashSet<GarrisonSite>();

        for (var entry : blocks.long2ObjectEntrySet()) {
            long key = entry.getLongKey();
            var indexed = chunks.get(key);
            if (indexed == null) {
                setDirty();
                continue;
            }
            var chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
            for (var change : entry.getValue().long2ObjectEntrySet()) {
                long pos = change.getLongKey();
                Block installed = chunk == null ? change.getValue() : chunk.getBlockState(BlockPos.of(pos)).getBlock();
                if (installed == null) {
                    pendingBlocks.computeIfAbsent(key, unused -> new Long2ObjectOpenHashMap<>()).putIfAbsent(pos, null);
                    for (var site : indexed) {
                        if (site.original.containsKey(pos) || site.cages.contains(pos) && !site.retiredCages.contains(pos))
                            unread.add(site);
                    }
                    continue;
                }
                setDirty();
                for (var site : indexed) {
                    if (site.updateMissing(pos, installed)) clearance.add(site);
                    if (installed != Blocks.SPAWNER && installed != Blocks.TRIAL_SPAWNER
                            && site.cages.contains(pos) && site.retiredCages.add(pos)) {
                        String cage = "cage:" + pos;
                        int released = site.trialReserve.getOrDefault(cage, 0);
                        site.trialReserve.remove(cage);
                        if (!site.cleared) { site.credit += released; site.initialPosts += released; }
                    }
                }
            }
        }
        for (var site : clearance) {
            boolean active = !site.cleared && sites.get(site.id) == site;
            if (active && unread.contains(site)) {
                pendingClearance.add(site);
                continue;
            }
            setDirty();
            if (!active) continue;
            site.checkCleared();
            if (site.cleared) notifyCleared(level, site);
        }
    }

    private static void loaded(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        level.getServer().execute(() -> {
            var data = get(level);
            long key = chunk.getPos().toLong();
            var sites = data.chunks.get(key);
            if (sites == null) return;
            for (var site : sites) {
                var positions = site.byChunk.get(key);
                if (positions != null) for (long pos : positions) data.queueBlock(key, pos);
                for (long pos : site.cages) {
                    if (!site.retiredCages.contains(pos) && ChunkPos.asLong(BlockPos.of(pos)) == key) data.queueBlock(key, pos);
                }
            }
        });
    }

    private static void unloaded(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var chunk = event.getChunk();
        var data = get(level);
        var queued = data.pendingBlocks.get(chunk.getPos().toLong());
        if (queued == null) return;
        for (var change : queued.long2ObjectEntrySet()) {
            Block snapshot = chunk.getBlockState(BlockPos.of(change.getLongKey())).getBlock();
            if (change.getValue() != snapshot) {
                change.setValue(snapshot);
                data.setDirty();
            }
        }
    }

    private static void stopping(ServerStoppingEvent event) {
        for (var level : event.getServer().getAllLevels()) flush(level);
    }

    public static void flush(ServerLevel level) {
        get(level).settle(level);
    }

    private static void notifyCleared(ServerLevel level, GarrisonSite site) {
        if (site.rewarded) return;
        site.rewarded = true;
        get(level).setDirty();
        var bounds = AABB.of(site.bounds);
        var center = site.bounds.getCenter();
        Player nearest = null;
        double best = Double.MAX_VALUE;
        for (var player : level.players()) {
            if (bounds.distanceToSqr(player.position()) > 16 * 16) continue;
            player.displayClientMessage(Component.translatable("mc_mod_rules.garrison_cleared"),true);
            double distance = player.distanceToSqr(Vec3.atCenterOf(center));
            if (player.isAlive() && !player.isSpectator() && distance < best) { nearest = player; best = distance; }
        }
        boolean unattended = nearest == null;
        Vec3 drop;
        if (unattended) {
            BlockPos air = center.above();
            while (air.getY() < level.getMaxBuildHeight() && (!level.isEmptyBlock(air) || !level.isEmptyBlock(air.above()))) air = air.above();
            drop = Vec3.atCenterOf(air);
        } else drop = nearest.position();
        int tier = site.base <= 3 ? 1 : site.base <= 8 ? 2 : 3;
        supply(level,drop,unattended,"tfc:wood/support/oak",8*tier);
        supply(level,drop,unattended,"tfc:burlap_cloth",2*tier);
        supply(level,drop,unattended,"tfc:ore/emerald",tier);
        if (tier == 1) supply(level,drop,unattended,"tfc:torch",8);
        else {
            supply(level,drop,unattended,"tfc:fire_clay",4*(tier-1));
            supply(level,drop,unattended,"born_in_chaos_v1:pieceofdarkmetal",3*(tier-1));
            if (tier == 3) supply(level,drop,unattended,"tfc:powder/graphite",4);
        }
        if (nearest != null) nearest.displayClientMessage(Component.translatable("mc_mod_rules.garrison_cleared_reward"),false);
    }
    private static void supply(ServerLevel level, Vec3 pos, boolean unattended, String id, int count) {
        var stack = new ItemStack(CreatureResources.item(id),count);
        while (!stack.isEmpty()) {
            var item = new ItemEntity(level,pos.x,pos.y + .25,pos.z,stack.split(stack.getMaxStackSize()));
            if (unattended) { item.setNoGravity(true); item.setDeltaMovement(Vec3.ZERO); }
            item.setDefaultPickUpDelay(); level.addFreshEntity(item);
        }
    }
    private static GarrisonSite cage(ServerLevel level, BlockPos pos) {
        var list = get(level).chunks.get(ChunkPos.asLong(pos));
        if (list == null) return null;
        String key = "cage:" + pos.asLong();
        for (var s : list) if (s.sources.containsKey(key) && !s.retiredCages.contains(pos.asLong())) return s;
        return null;
    }
    public static boolean rosterOwns(ServerLevel level, BlockPos pos, Entity mob) {
        return NaturalEnemies.active(mob.getType()) && !CombatMobs.unique(mob.getType()) && cage(level,pos) != null;
    }
    public static boolean ordinaryCage(ServerLevel level, BlockPos pos) {
        var s = cage(level,pos);
        return s != null && !s.sources.get("cage:" + pos.asLong()).mixed();
    }
    public static boolean allowTrial(ServerLevel level, BlockPos pos) {
        var s = cage(level,pos);
        if (s == null) return true;
        if (s.cleared) return false;
        if (s.trialReserve.getOrDefault("cage:" + pos.asLong(),0) > 0) return true;
        s.advance(EncounterCalendar.ticks(level));
        return s.credit > 0 && !engaged(level,s);
    }
    public static void trialJoined(ServerLevel level, BlockPos pos, UUID id) {
        var s = cage(level,pos);
        if (s == null || !(level.getEntity(id) instanceof Mob m)
                || !NaturalEnemies.active(m.getType()) || CombatMobs.unique(m.getType())) return;
        String key = "cage:" + pos.asLong();
        if (s.trialReserve.getOrDefault(key,0) > 0) s.trialReserve.merge(key,-1,Integer::sum);
        else { m.getPersistentData().putBoolean(REINFORCEMENT,true); s.credit--; s.initialPosts = Math.min(s.credit,s.initialPosts); }
        mark(m,s.id,level); s.live.put(id,key); get(level).setDirty();
    }

    public static Set<SpawnerData> overrideGuards(ServerLevel level, BlockPos pos, List<SpawnerData> pool) {
        var indexed = get(level).chunks.get(ChunkPos.asLong(pos));
        if (indexed == null) return Set.of();
        Set<SpawnerData> result = new HashSet<>();
        for (var s : indexed) {
            if (s.structure.isEmpty() || !s.bounds.isInside(pos) || s.sources.keySet().stream().noneMatch(k -> k.startsWith("area:"))) continue;
            var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(ResourceLocation.parse(s.structure));
            if (structure == null) continue;
            for (var entry : structure.spawnOverrides().values()) {
                if (entry.boundingBox() == StructureSpawnOverride.BoundingBoxType.PIECE
                    && !level.structureManager().getStructureWithPieceAt(pos,structure).isValid()) continue;
                for (var e : entry.spawns().unwrap()) if (NaturalEnemies.active(e.type) && !CombatMobs.unique(e.type) && pool.contains(e)) result.add(e);
            }
        }
        return result;
    }
    private static Garrisons load(CompoundTag root, HolderLookup.Provider lookup) {
        var data = new Garrisons();
        for (var raw : root.getList("Sites",Tag.TAG_COMPOUND)) {
            var s = GarrisonSite.load((CompoundTag)raw); data.sites.put(s.id,s); data.index(s,true);
        }
        for (var raw : root.getList("PendingBlocks", Tag.TAG_COMPOUND)) {
            var saved = (CompoundTag) raw;
            long pos = saved.getLong("Pos");
            Block snapshot = null;
            if (saved.contains("Block", Tag.TAG_STRING)) {
                var blockId = ResourceLocation.tryParse(saved.getString("Block"));
                if (blockId != null) snapshot = BuiltInRegistries.BLOCK.getOptional(blockId).orElse(null);
            }
            long chunk = ChunkPos.asLong(BlockPos.of(pos));
            data.pendingBlocks.computeIfAbsent(chunk, unused -> new Long2ObjectOpenHashMap<>()).put(pos, snapshot);
        }
        for (var id : root.getList("PendingClearance", Tag.TAG_STRING)) {
            var site = data.sites.get(id.getAsString());
            if (site != null && !site.cleared) data.pendingClearance.add(site);
        }
        return data;
    }
    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider lookup) {
        var list = new ListTag();
        sites.values().forEach(site -> list.add(site.save()));
        root.put("Sites", list);
        if (!pendingBlocks.isEmpty()) {
            var blocks = new ListTag();
            for (var queued : pendingBlocks.values()) {
                for (var change : queued.long2ObjectEntrySet()) {
                    var saved = new CompoundTag();
                    saved.putLong("Pos", change.getLongKey());
                    Block snapshot = change.getValue();
                    if (snapshot != null) saved.putString("Block", BuiltInRegistries.BLOCK.getKey(snapshot).toString());
                    blocks.add(saved);
                }
            }
            root.put("PendingBlocks", blocks);
        }
        if (!pendingClearance.isEmpty()) {
            var clearance = new ListTag();
            for (var site : pendingClearance) clearance.add(StringTag.valueOf(site.id));
            root.put("PendingClearance", clearance);
        }
        return root;
    }
}
