package local.mcmod.rules;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

public final class NaturalEnemies extends SavedData {
    private static final TagKey<EntityType<?>> HUNTERS = tag("active_hunters"), NEUTRALS = tag("neutral_encounters");
    private static final String COUNTED = "mc_mod_natural_individual";
    private static final Factory<NaturalEnemies> FACTORY = new Factory<>(NaturalEnemies::new, NaturalEnemies::load, null);
    private int target;
    private long nativeCount, modCount;
    public static final String TERRAIN_SPAWN = "mc_mod_initial_wildlife";
    private record Budget(int target, long vanilla, long modded) {}
    private static final ConcurrentHashMap<ServerLevel,Budget> published = new ConcurrentHashMap<>();

    static void publish(LevelTickEvent.Pre e) {
        if (e.getLevel() instanceof ServerLevel level && (level.getGameTime() % 20 == 0 || !published.containsKey(level)))
            current(level).publish(level);
    }
    static void unload(LevelEvent.Unload e) {
        if (e.getLevel() instanceof ServerLevel level) published.remove(level);
    }
    private void publish(ServerLevel level) { published.put(level,new Budget(target,nativeCount,modCount)); }

    private static TagKey<EntityType<?>> tag(String id) {
        return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("mc_mod", id));
    }
    public static boolean active(EntityType<?> type) {
        return !type.is(NEUTRALS) && (type.getCategory() == MobCategory.MONSTER || type.is(HUNTERS));
    }
    private static boolean modded(EntityType<?> type) {
        return !BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals("minecraft");
    }
    private static NaturalEnemies current(ServerLevel level) {
        NaturalEnemies data = level.getDataStorage().computeIfAbsent(FACTORY, "mc_mod_natural_individuals");
        int phase = EncounterCalendar.phase(EncounterCalendar.day(level));
        int target = phase == 0 ? 5 : phase < 3 ? 15 : 60;
        if (target != data.target) {
            data.target = target;
            data.nativeCount = data.modCount = 0;
            data.setDirty();
        }
        return data;
    }
    private static final class Pool {
        final List<SpawnerData> entries = new ArrayList<>();
        int weight;
        double individuals;
        void add(SpawnerData e) {
            int w = e.getWeight().asInt();
            entries.add(e);
            weight += w;
            individuals += w * ((e.minCount + e.maxCount) * .5);
        }
        Optional<SpawnerData> pick(RandomSource random) {
            return WeightedRandomList.create(entries).getRandom(random);
        }
        double mean() { return individuals / weight; }
    }

    public static Optional<SpawnerData> select(ServerLevel level, BlockPos pos, WeightedRandomList<SpawnerData> candidates,
            RandomSource random) {
        var guards = Garrisons.overrideGuards(level, pos, candidates.unwrap());
        var data = current(level);
        return select(candidates,random,new Budget(data.target,data.nativeCount,data.modCount),guards);
    }

    public static Optional<SpawnerData> terrain(ServerLevel level, WeightedRandomList<SpawnerData> candidates, RandomSource random) {
        // Chunk decoration runs on worker threads. Its read-only snapshot never loads or mutates SavedData.
        Budget snapshot = published.get(level);
        return snapshot == null ? candidates.getRandom(random) : select(candidates,random,snapshot,java.util.Set.of());
    }
    private static Optional<SpawnerData> select(WeightedRandomList<SpawnerData> candidates, RandomSource random,
            Budget budget, java.util.Set<SpawnerData> guards) {
        Pool vanilla = new Pool(), mods = new Pool(), neutral = new Pool();
        for (SpawnerData e : candidates.unwrap()) {
            if (guards.contains(e)) continue;
            (active(e.type) ? (modded(e.type) ? mods : vanilla) : neutral).add(e);
        }
        int hostileWeight = vanilla.weight + mods.weight;
        if (hostileWeight == 0) return guards.isEmpty() ? candidates.getRandom(random) : neutral.pick(random);
        // Preserve each habitat's native chance of selecting wildlife or a neutral mob.
        if (neutral.weight != 0 && random.nextInt(neutral.weight + hostileWeight) < neutral.weight) return neutral.pick(random);
        double p = budget.target / 100d;
        double debt = p * (budget.vanilla + budget.modded) - budget.modded;
        // Work in individuals, allowing a native pack to finish. Debt is recalculated from real admissions.
        double wanted = Math.clamp(p + debt / 20d, 0, 1);
        if (vanilla.weight == 0 || mods.weight == 0) {
            // With a single local faction, never introduce an out-of-biome species. A saturated
            // faction can skip an active slot while other habitat/category passes catch up.
            boolean modOnly = vanilla.weight == 0;
            if (neutral.weight > 0 && ((modOnly && debt < -2) || (!modOnly && debt > 2))) {
                if (random.nextFloat() >= (modOnly ? wanted : 1 - wanted)) return neutral.pick(random);
            }
            return (modOnly ? mods : vanilla).pick(random);
        }
        double m = wanted / mods.mean(), v = (1 - wanted) / vanilla.mean();
        return (random.nextDouble() * (m + v) < m ? mods : vanilla).pick(random);
    }

    public static void admitted(ServerLevel level, Entity entity) {
        if (!(entity instanceof Mob mob) || !active(mob.getType()) || mob.getPersistentData().getBoolean(COUNTED)
                || mob.getPersistentData().contains(Garrisons.MEMBER)) return;
        mob.getPersistentData().putBoolean(COUNTED, true);
        NaturalEnemies data = current(level);
        if (modded(mob.getType())) data.modCount++; else data.nativeCount++;
        data.publish(level);
        data.setDirty();
    }

    private static NaturalEnemies load(CompoundTag tag, HolderLookup.Provider lookup) {
        NaturalEnemies data = new NaturalEnemies();
        data.target = tag.getInt("Target");
        data.nativeCount = tag.getLong("Vanilla");
        data.modCount = tag.getLong("Modded");
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        tag.putInt("Target", target);
        tag.putLong("Vanilla", nativeCount);
        tag.putLong("Modded", modCount);
        return tag;
    }
}
