package local.mcmod.rules;

import com.bobmowzie.mowziesmobs.server.world.BiomeChecker;
import com.bobmowzie.mowziesmobs.server.world.spawn.SpawnHandler;
import com.github.alexthe666.alexsmobs.config.BiomeConfig;
import com.github.alexthe666.citadel.config.biome.SpawnBiomeData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.util.Helpers;
import net.dries007.tfc.world.TFCChunkGenerator;
import net.dries007.tfc.world.ChunkGeneratorExtension;
import net.dries007.tfc.world.chunkdata.ChunkData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent.SpawnPlacementCheck;
import net.neoforged.neoforge.event.level.LevelEvent.PotentialSpawns;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.apache.commons.lang3.tuple.Pair;

/** Run the author's own biome predicate against the habitats present in this TFC column. */
public final class CreatureHabitats {
    private static final Map<String, Pair<String, SpawnBiomeData>> ALEX = new ConcurrentHashMap<>();
    private static final TagKey<Biome> LAKE = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_lake"));
    private static final List<ResourceKey<Biome>> LAND = List.of(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW,
        Biomes.FOREST, Biomes.FLOWER_FOREST, Biomes.DARK_FOREST, Biomes.BIRCH_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST,
        Biomes.TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA, Biomes.SNOWY_TAIGA, Biomes.SNOWY_PLAINS, Biomes.GROVE,
        Biomes.JUNGLE, Biomes.SPARSE_JUNGLE, Biomes.BAMBOO_JUNGLE, Biomes.SAVANNA, Biomes.DESERT, Biomes.BADLANDS,
        Biomes.SWAMP, Biomes.MANGROVE_SWAMP, Biomes.MUSHROOM_FIELDS, Biomes.WINDSWEPT_HILLS,
        Biomes.STONY_PEAKS, Biomes.SNOWY_SLOPES, Biomes.FROZEN_PEAKS);
    private static final List<ResourceKey<Biome>> SEA = List.of(Biomes.OCEAN, Biomes.COLD_OCEAN, Biomes.FROZEN_OCEAN,
        Biomes.LUKEWARM_OCEAN, Biomes.WARM_OCEAN);
    private static final List<ResourceKey<Biome>> DEEP = List.of(Biomes.DEEP_OCEAN, Biomes.DEEP_COLD_OCEAN,
        Biomes.DEEP_FROZEN_OCEAN, Biomes.DEEP_LUKEWARM_OCEAN);
    private static final List<ResourceKey<Biome>> RIVER = List.of(Biomes.RIVER, Biomes.FROZEN_RIVER);
    private static final List<ResourceKey<Biome>> COAST = List.of(Biomes.BEACH, Biomes.SNOWY_BEACH, Biomes.STONY_SHORE);
    private static final List<ResourceKey<Biome>> CAVES = List.of(Biomes.DRIPSTONE_CAVES, Biomes.LUSH_CAVES);

    public static boolean tfc(Holder<Biome> biome) {
        return biome.is(key -> key.location().getNamespace().equals("tfc"));
    }

    public static boolean candidates(Holder<Biome> biome, Predicate<Holder<Biome>> authored) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return false;
        var registry = server.registryAccess().registryOrThrow(Registries.BIOME);
        return matches(registry, geography(biome), authored) || matches(registry, CAVES, authored);
    }

    public static boolean alexCandidates(Pair<String, SpawnBiomeData> config, Holder<Biome> biome) {
        String key = config.getLeft().substring(config.getLeft().indexOf(':') + 1).replaceFirst("_spawns$", "");
        ALEX.put(key, config);
        return candidates(biome, candidate -> alex(config, candidate));
    }

    private static boolean alex(Pair<String, SpawnBiomeData> config, Holder<Biome> biome) {
        return BiomeConfig.test(config, biome, biome.unwrapKey().orElseThrow().location());
    }

    private static List<ResourceKey<Biome>> geography(Holder<Biome> biome) {
        if (biome.is(Tags.Biomes.IS_DEEP_OCEAN)) return DEEP;
        if (biome.is(Tags.Biomes.IS_OCEAN)) return SEA;
        if (biome.is(Tags.Biomes.IS_BEACH)) return COAST;
        if (biome.is(Tags.Biomes.IS_RIVER) || biome.is(LAKE)) return RIVER;
        return LAND;
    }

    private static boolean matches(Registry<Biome> registry, List<ResourceKey<Biome>> candidates,
                                   Predicate<Holder<Biome>> authored) {
        for (var key : candidates) if (authored.test(registry.getHolderOrThrow(key))) return true;
        return false;
    }

    private static List<ResourceKey<Biome>> column(Holder<Biome> biome, ChunkData data, BlockPos pos,
                                                   boolean underground, boolean mushrooms) {
        float temperature = Helpers.adjustAverageTemperatureByElevation(pos.getY(), data.getAverageSeaLevelTemp(pos), TFCChunkGenerator.SEA_LEVEL_Y);
        float rain = data.getAverageRainfall(pos);
        var forest = data.getForestType();
        var terrain = geography(biome);
        ResourceKey<Biome> habitat;
        if (terrain == DEEP) habitat = temperature < -3 ? Biomes.DEEP_FROZEN_OCEAN : temperature < 8 ? Biomes.DEEP_COLD_OCEAN
            : temperature > 17 ? Biomes.DEEP_LUKEWARM_OCEAN : Biomes.DEEP_OCEAN;
        else if (terrain == SEA) habitat = temperature < -3 ? Biomes.FROZEN_OCEAN : temperature < 8 ? Biomes.COLD_OCEAN
            : temperature > 21 ? Biomes.WARM_OCEAN : temperature > 15 ? Biomes.LUKEWARM_OCEAN : Biomes.OCEAN;
        else if (terrain == RIVER) habitat = temperature < -3 ? Biomes.FROZEN_RIVER : Biomes.RIVER;
        else if (terrain == COAST) habitat = temperature < 0 ? Biomes.SNOWY_BEACH
            : biome.is(Tags.Biomes.IS_STONY_SHORES) ? Biomes.STONY_SHORE : Biomes.BEACH;
        else if (biome.is(Tags.Biomes.IS_SWAMP)) habitat = temperature > 17 ? Biomes.MANGROVE_SWAMP : Biomes.SWAMP;
        else if (temperature >= 18 && rain >= 260 && !forest.isNone()) habitat = forest.isEdge() ? Biomes.SPARSE_JUNGLE : Biomes.JUNGLE;
        else if (forest.isSavanna()) habitat = Biomes.SAVANNA;
        else if (forest.isPrimary() || forest.isSecondary() || forest.isEdge() || forest.isDead()) {
            habitat = temperature < 0 ? Biomes.SNOWY_TAIGA : temperature < 9 ? Biomes.TAIGA :
                forest.isPrimary() && rain >= 280 ? Biomes.DARK_FOREST : Biomes.FOREST;
        } else if (temperature < 0) habitat = Biomes.SNOWY_PLAINS;
        else if (biome.is(Tags.Biomes.IS_BADLANDS)) habitat = Biomes.BADLANDS;
        else if (temperature >= 17 && rain < 110) habitat = Biomes.DESERT;
        else habitat = Biomes.PLAINS;
        var habitats = new ArrayList<ResourceKey<Biome>>(5);
        habitats.add(habitat);
        if (underground) habitats.add(rain > 270 && temperature > 10 ? Biomes.LUSH_CAVES : Biomes.DRIPSTONE_CAVES);
        if (terrain != LAND) return habitats;
        if (biome.is(Tags.Biomes.IS_MOUNTAIN) || biome.is(Tags.Biomes.IS_HILL)) {
            var upland = temperature <= 1 ? Biomes.FROZEN_PEAKS : temperature < 7 ? Biomes.SNOWY_SLOPES :
                biome.is(Tags.Biomes.IS_MOUNTAIN) ? Biomes.STONY_PEAKS : Biomes.WINDSWEPT_HILLS;
            habitats.add(upland);
        }
        if (mushrooms && rain > 270 && forest.isPrimary()) habitats.add(Biomes.MUSHROOM_FIELDS);
        if (habitat == Biomes.FOREST) habitats.addAll(forest.isPrimary()
            ? List.of(Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.BIRCH_FOREST)
            : List.of(Biomes.FLOWER_FOREST, Biomes.BIRCH_FOREST));
        if (habitat == Biomes.TAIGA && forest.isPrimary()) habitats.add(Biomes.OLD_GROWTH_SPRUCE_TAIGA);
        if (habitat == Biomes.PLAINS && rain >= 140) habitats.addAll(List.of(Biomes.MEADOW, Biomes.SUNFLOWER_PLAINS));
        return habitats;
    }

    public static boolean structure(Structure.GenerationContext context, Holder<Biome> biome, int surfaceY, Predicate<Holder<Biome>> authored) {
        if (!tfc(biome) || !(context.chunkGenerator() instanceof ChunkGeneratorExtension generator)) return authored.test(biome);
        var chunk = context.chunkPos();
        var pos = chunk.getMiddleBlockPosition(surfaceY);
        var data = generator.chunkDataGenerator().createAndGenerate(chunk);
        return matches(context.registryAccess().registryOrThrow(Registries.BIOME), column(biome, data, pos, false, false), authored);
    }

    public static boolean alexAt(Pair<String, SpawnBiomeData> config, ServerLevelAccessor world, BlockPos pos) {
        var biome = world.getBiome(pos);
        if (!tfc(biome) || world.getLevel().dimension() != Level.OVERWORLD) return alex(config, biome);
        return sample(world, pos, biome).accepts(candidate -> alex(config, candidate));
    }

    private record Sample(Registry<Biome> registry, List<ResourceKey<Biome>> habitats, FluidState water) {
        boolean accepts(Predicate<Holder<Biome>> authored) { return matches(registry, habitats, authored); }
    }

    private static Sample sample(ServerLevelAccessor world, BlockPos pos, Holder<Biome> biome) {
        var data = ChunkData.get(world, pos);
        boolean cave = pos.getY() + 8 < world.getHeight(Heightmap.Types.WORLD_SURFACE_WG, pos.getX(), pos.getZ());
        boolean mushrooms = world.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.MYCELIUM)
            || world.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.BROWN_MUSHROOM)
            || world.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.RED_MUSHROOM);
        return new Sample(world.registryAccess().registryOrThrow(Registries.BIOME), column(biome, data, pos, cave, mushrooms), world.getFluidState(pos));
    }

    private static boolean adapted(ResourceLocation id) {
        return id.getNamespace().equals("alexsmobs") || id.getNamespace().equals("mowziesmobs");
    }

    static void pool(PotentialSpawns event) {
        if (!(event.getLevel() instanceof ServerLevelAccessor world) || world.getLevel().dimension() != Level.OVERWORLD) return;
        var entries = event.getSpawnerDataList();
        if (entries.stream().noneMatch(entry -> adapted(BuiltInRegistries.ENTITY_TYPE.getKey(entry.type)))) return;
        var pos = event.getPos();
        var biome = world.getBiome(pos);
        if (!tfc(biome)) return;
        var sample = sample(world, pos, biome);
        for (var entry : entries.stream().filter(entry -> !allowed(BuiltInRegistries.ENTITY_TYPE.getKey(entry.type), sample)).toList())
            event.removeSpawnerData(entry);
    }

    static void spawn(SpawnPlacementCheck event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL && event.getSpawnType() != MobSpawnType.CHUNK_GENERATION) return;
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntityType());
        if (!adapted(id)) return;
        var world = event.getLevel();
        var pos = event.getPos();
        var biome = world.getBiome(pos);
        if (world.getLevel().dimension() != Level.OVERWORLD || !tfc(biome)) return;
        if (!allowed(id, sample(world, pos, biome))) event.setResult(SpawnPlacementCheck.Result.FAIL);
    }

    private static boolean allowed(ResourceLocation id, Sample sample) {
        String name = id.getPath();
        if (id.getNamespace().equals("mowziesmobs")) {
            BiomeChecker checker = switch (name) {
                case "foliaath" -> SpawnHandler.FOLIAATH_BIOME_CHECKER;
                case "umvuthana_raptor", "umvuthana_raptor_ambush", "umvuthana_crane", "umvuthana" -> SpawnHandler.UMVUTHANA_RAPTOR_BIOME_CHECKER;
                case "grottol" -> SpawnHandler.GROTTOL_BIOME_CHECKER;
                case "lantern" -> SpawnHandler.LANTERN_BIOME_CHECKER;
                case "naga" -> SpawnHandler.NAGA_BIOME_CHECKER;
                case "bluff" -> SpawnHandler.BLUFF_BIOME_CHECKER;
                case "elokosa", "elokosa_howler" -> SpawnHandler.ELOKOSA_HOWLER_BIOME_CHECKER;
                default -> null;
            };
            return checker == null || sample.accepts(checker::isBiomeInConfig);
        }
        if (id.getNamespace().equals("alexsmobs")) {
            var config = ALEX.get(name.equals("centipede_head") ? "cave_centipede" : name);
            if (config != null && !sample.accepts(biome -> alex(config, biome))) return false;
            if (!sample.water.isEmpty()) {
                var tag = switch (name) {
                    case "orca", "cachalot_whale", "giant_squid", "blobfish", "frilled_shark", "hammerhead_shark",
                         "mimic_octopus", "mantis_shrimp", "lobster", "flying_fish", "comb_jelly", "skelewag" -> TFCTags.Fluids.SALT_WATER;
                    case "platypus", "terrapin", "catfish", "devils_hole_pupfish", "triops", "alligator_snapping_turtle" -> TFCTags.Fluids.ANY_FRESH_WATER;
                    default -> null;
                };
                if (tag != null) return sample.water.is(tag);
            }
        }
        return true;
    }
}
