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
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Keep the authored positions while the generator owns them. Each generation worker has its own scope. */
public final class GarrisonCapture {
    private static final ThreadLocal<GarrisonCapture> CURRENT = new ThreadLocal<>();
    private final GarrisonCapture parent;
    final WorldGenLevel world;
    final String id, structure;
    final BoundingBox box;
    final LongOpenHashSet expected = new LongOpenHashSet(), finished = new LongOpenHashSet();
    final Long2ObjectOpenHashMap<Block> original = new Long2ObjectOpenHashMap<>();
    final Map<String, GarrisonSite.Source> sources = new HashMap<>();
    final Map<UUID, String> guards = new HashMap<>();
    private final LongOpenHashSet cages = new LongOpenHashSet();
    private final BlockPos anchor;

    private GarrisonCapture(WorldGenLevel world, String id, String structure, BoundingBox box, BlockPos anchor) {
        this.world = world; this.id = id; this.structure = structure; this.box = box; this.anchor = anchor;
        parent = CURRENT.get();
        CURRENT.set(this);
    }

    public static GarrisonCapture structure(WorldGenLevel level, StructureStart start, BoundingBox clip) {
        var structure = start.getStructure();
        var key = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(structure).toString();
        var box = start.getBoundingBox();
        var capture = new GarrisonCapture(level, key + "@" + start.getChunkPos().toLong(), key, box, box.getCenter());
        for (var piece : start.getPieces()) {
            var b = piece.getBoundingBox();
            for (int x = b.minX() >> 4; x <= b.maxX() >> 4; x++)
                for (int z = b.minZ() >> 4; z <= b.maxZ() >> 4; z++) {
                    long chunk = ChunkPos.asLong(x, z);
                    capture.expected.add(chunk);
                    if (clip.intersects(x << 4, z << 4, (x << 4) + 15, (z << 4) + 15)) capture.finished.add(chunk);
                }
        }
        for (var entry : structure.spawnOverrides().entrySet()) {
            List<SpawnerData> eligible = entry.getValue().spawns().unwrap().stream()
                .filter(e -> NaturalEnemies.active(e.type) && !CombatMobs.unique(e.type)).toList();
            if (eligible.isEmpty()) continue;
            var options = new ArrayList<GarrisonSite.Kind>();
            double members = 0, weights = 0;
            for (SpawnerData e : eligible) {
                int weight = e.getWeight().asInt();
                options.add(new GarrisonSite.Kind(typeData(e.type), weight, false));
                members += (e.minCount + e.maxCount) * .5 * weight;
                weights += weight;
            }
            capture.sources.put("area:" + entry.getKey().getName(), new GarrisonSite.Source(box.getCenter(),
                Math.max(1, (int)Math.ceil(members / weights)), options, false, true));
        }
        return capture;
    }

    public static GarrisonCapture dungeon(WorldGenLevel level, BlockPos pos) {
        var c = new GarrisonCapture(level, "monster_room@" + pos.asLong(), "", BoundingBox.fromCorners(pos.offset(-5,-1,-5), pos.offset(5,4,5)), pos);
        long chunk = new ChunkPos(pos).toLong();
        c.expected.add(chunk); c.finished.add(chunk);
        return c;
    }
    public static boolean generating(Object level) {
        var c = CURRENT.get();
        return c != null && c.world == level;
    }
    public static GarrisonCapture template(WorldGenLevel level, BlockPos origin, BoundingBox bounds) {
        var c = new GarrisonCapture(level, "template@" + origin.asLong() + "/" + bounds.getCenter().asLong(), "", bounds, origin);
        long chunk = new ChunkPos(origin).toLong();
        c.expected.add(chunk); c.finished.add(chunk);
        return c;
    }

    // Record structural material only when the structure writes it. Soil, terrain left in place,
    // chests, furnishing, decorative markers and later player placements never enter the denominator.
    private static boolean structural(BlockState s) {
        Block b = s.getBlock();
        if (s.isAir() || s.hasBlockEntity() || b instanceof LeavesBlock || b instanceof FallingBlock
                || s.is(BlockTags.DIRT) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(BlockTags.BASE_STONE_NETHER)
                || s.is(BlockTags.SAND) || s.is(BlockTags.FLOWERS)) return false;
        String name = BuiltInRegistries.BLOCK.getKey(b).getPath();
        if (name.contains("carpet") || name.contains("potted") || name.contains("lantern") || name.contains("statue")
                || name.contains("trophy") || name.contains("pile") || name.contains("ore/") || name.startsWith("rock/raw/")
                || name.contains("bookshelf") || name.contains("workbench") || name.contains("crafting_table")) return false;
        return s.is(BlockTags.PLANKS) || s.is(BlockTags.LOGS) || s.is(BlockTags.WOOL) || b instanceof StairBlock || b instanceof IronBarsBlock
            || b instanceof SlabBlock || b instanceof WallBlock || b instanceof FenceBlock || b instanceof RotatedPillarBlock
            || s.is(BlockTags.TERRACOTTA) || name.contains("brick") || name.contains("cobble")
            || name.contains("polished") || name.contains("chiseled") || name.contains("tile") || name.contains("plank")
            || name.contains("pillar") || name.contains("beam") || name.contains("support") || name.contains("thatch")
            || name.contains("timber") || name.contains("shingle") || name.contains("roof") || name.contains("sandstone")
            || name.contains("basalt") || name.contains("prismarine") || name.contains("cut_") || name.contains("concrete")
            || name.contains("purpur") || name.equals("glass") || name.endsWith("_glass") || name.endsWith("glass_pane")
            || name.contains("blackstone") || name.contains("obsidian") || name.endsWith("_block") && (name.contains("copper") || name.contains("quartz") || name.contains("bone"));
    }

    public static boolean newTerrainMaterial(Object level, BlockPos pos, BlockState state) {
        var c = CURRENT.get();
        if (c == null || c.world != level || !c.box.isInside(pos) || !c.world.hasChunk(pos.getX() >> 4,pos.getZ() >> 4)) return false;
        boolean stoneOrIce = state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.BASE_STONE_NETHER)
            || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.PACKED_ICE) || state.is(Blocks.BLUE_ICE)
            || BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().startsWith("rock/raw/");
        return stoneOrIce && !c.world.getBlockState(pos).is(state.getBlock());
    }

    public static void block(Object level, BlockPos pos, BlockState state, boolean authoredTerrain) {
        GarrisonCapture c = CURRENT.get();
        if (c == null || c.world != level || !c.box.isInside(pos)) return;
        long key = pos.asLong();
        if (authoredTerrain || structural(state)) c.original.put(key, state.getBlock()); else if (c.original.get(key) != state.getBlock()) c.original.remove(key);
        if (state.is(Blocks.SPAWNER) || state.is(Blocks.TRIAL_SPAWNER)) c.cages.add(key);
        else c.cages.remove(key);
    }

    static CompoundTag typeData(EntityType<?> type) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
        return tag;
    }

    public static void prepare(Object world, Entity entity) {
        var c = CURRENT.get();
        if (c == null || c.world != world || !(entity instanceof Mob mob) || !c.box.isInside(mob.blockPosition())
                || !NaturalEnemies.active(mob.getType()) || CombatMobs.unique(mob.getType())) return;
        Garrisons.mark(mob, c.id, c.world.getLevel());
    }

    public static void joined(Object world, Entity entity) {
        var c = CURRENT.get();
        if (c == null || c.world != world || !(entity instanceof Mob mob) || !c.id.equals(mob.getPersistentData().getString(Garrisons.MEMBER))) return;
        String key = "guard:" + mob.getUUID();
        boolean siteEncounter = mob.getPersistentData().getBoolean(CombatMobs.SITE);
        CompoundTag data = mob.saveWithoutId(new CompoundTag());
        for (String field : List.of("UUID","Pos","Motion","Rotation","Health","HurtTime","DeathTime","Brain","Leash","Passengers","NeoForgeData","ForgeData"))
            data.remove(field);
        data.putString("id", BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString());
        c.sources.put(key, new GarrisonSite.Source(mob.blockPosition(), 1, List.of(new GarrisonSite.Kind(data,1,siteEncounter)), false, false));
        c.guards.put(mob.getUUID(), key);
    }

    private void readCages() {
        for (long key : cages) {
            BlockPos pos = BlockPos.of(key);
            var be = world.getBlockEntity(pos);
            var choices = new ArrayList<GarrisonSite.Kind>();
            int count;
            boolean mixed = false;
            boolean trial = be instanceof TrialSpawnerBlockEntity;
            if (be instanceof SpawnerBlockEntity spawner) {
                var tag = spawner.getSpawner().save(new CompoundTag());
                for (var raw : tag.getList("SpawnPotentials", Tag.TAG_COMPOUND)) {
                    var entry = (CompoundTag)raw;
                    mixed |= addChoice(choices, entry.getCompound("data").getCompound("entity"), entry.getInt("weight"));
                }
                if (choices.isEmpty()) addChoice(choices, tag.getCompound("SpawnData").getCompound("entity"), 1);
                count = Math.max(1, tag.getShort("MaxNearbyEntities"));
            } else if (be instanceof TrialSpawnerBlockEntity spawner) {
                var config = spawner.getTrialSpawner().getConfig();
                for (var entry : config.spawnPotentialsDefinition().unwrap())
                    addChoice(choices, entry.data().getEntityToSpawn(), entry.getWeight().asInt());
                if (choices.isEmpty()) addChoice(choices, be.saveWithoutMetadata(world.registryAccess()).getCompound("spawn_data").getCompound("entity"), 1);
                count = Math.max(1, config.calculateTargetTotalMobs(0));
            } else continue;
            if (!choices.isEmpty()) sources.put("cage:" + key, new GarrisonSite.Source(pos, count, choices, trial, false, mixed));
        }
    }

    private static boolean addChoice(List<GarrisonSite.Kind> choices, CompoundTag data, int weight) {
        var type = EntityType.byString(data.getString("id"));
        if (type.isEmpty()) return false;
        if (!NaturalEnemies.active(type.get()) || CombatMobs.unique(type.get())) return true;
        choices.add(new GarrisonSite.Kind(data.copy(), Math.max(1, weight), data.getCompound("NeoForgeData").getBoolean(CombatMobs.SITE)));
        return false;
    }

    public void end(boolean placed) {
        try {
            if (!placed) return;
            readCages();
            // A suppressed deferred site has no physical placement. Ignore empty, cancelled scopes.
            if (original.isEmpty() && cages.isEmpty() && guards.isEmpty() && sources.isEmpty() && finished.isEmpty()) return;
            var level = world.getLevel();
            level.getServer().execute(() -> Garrisons.get(level).merge(level, this));
        } finally {
            if (parent == null) CURRENT.remove(); else CURRENT.set(parent);
        }
    }
}
