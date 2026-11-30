package local.mcmod.rules;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.function.Supplier;
import net.dries007.tfc.world.feature.vein.DiscVeinConfig;
import net.dries007.tfc.world.feature.vein.DiscVeinFeature;
import net.dries007.tfc.world.feature.vein.KaolinDiscVeinFeature;
import net.dries007.tfc.world.feature.vein.VeinFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class OreGeneration {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, "mc_mod_rules");
    private static final DeferredRegister<PlacementModifierType<?>> PLACEMENTS = DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, "mc_mod_rules");
    private static final Supplier<DiscVeinFeature> RIVER_DISC = FEATURES.register("atfc_river_disc", () -> new DiscVeinFeature(DiscVeinConfig.CODEC));
    private static final Supplier<KaolinDiscVeinFeature> KAOLIN_DISC = FEATURES.register("atfc_kaolin_disc", () -> new KaolinDiscVeinFeature(DiscVeinConfig.CODEC));
    private static final Supplier<PlacementModifierType<OreBiomes>> ORE_BIOMES = PLACEMENTS.register("ore_biomes", () -> () -> OreBiomes.CODEC);
    private static final ResourceKey<Biome> RIVER = ResourceKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("tfc", "river"));
    private static final TagKey<Biome> KAOLIN = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("mc_mod", "atfc_kaolin"));

    public static void register(IEventBus bus) {
        FEATURES.register("tiered_vein", TieredVein::new);
        FEATURES.register("ore_host", OreHost::new);
        FEATURES.register(bus);
        PLACEMENTS.register(bus);
    }

    public static boolean acceptsCenter(VeinFeature<?, ?> feature, WorldGenLevel level, BlockPos pos) {
        if (feature != RIVER_DISC.get() && feature != KAOLIN_DISC.get()) return true;
        // A neighbour can ask for a center outside the buffered worldgen region.
        Holder<Biome> biome = level.getBiomeManager().withDifferentSource(level::getUncachedNoiseBiome).getBiome(pos);
        return feature == RIVER_DISC.get() ? biome.is(RIVER) : biome.is(KAOLIN);
    }

    private static final class OreBiomes extends PlacementFilter {
        static final MapCodec<OreBiomes> CODEC = Biome.LIST_CODEC.fieldOf("biomes").xmap(OreBiomes::new, p -> p.biomes);
        private final HolderSet<Biome> biomes;

        OreBiomes(HolderSet<Biome> biomes) { this.biomes = biomes; }
        @Override protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos) {
            return biomes.contains(context.getLevel().getBiome(pos));
        }
        @Override public PlacementModifierType<?> type() { return ORE_BIOMES.get(); }
    }

    // A newer terrain type can keep its fissure or spring while using the plain rock filling.
    private record HostConfig(HolderSet<Biome> biomes, Holder<ConfiguredFeature<?, ?>> mineral,
                              Holder<ConfiguredFeature<?, ?>> plain) implements FeatureConfiguration {
        static final Codec<HostConfig> CODEC = RecordCodecBuilder.create(i -> i.group(
            Biome.LIST_CODEC.fieldOf("biomes").forGetter(HostConfig::biomes),
            ConfiguredFeature.CODEC.fieldOf("mineral").forGetter(HostConfig::mineral),
            ConfiguredFeature.CODEC.fieldOf("plain").forGetter(HostConfig::plain)
        ).apply(i, HostConfig::new));
    }

    private static final class OreHost extends Feature<HostConfig> {
        OreHost() { super(HostConfig.CODEC); }
        @Override public boolean place(FeaturePlaceContext<HostConfig> ctx) {
            HostConfig config = ctx.config();
            Holder<ConfiguredFeature<?, ?>> feature = config.biomes.contains(ctx.level().getBiome(ctx.origin())) ? config.mineral : config.plain;
            return feature.value().place(ctx.level(), ctx.chunkGenerator(), ctx.random(), ctx.origin());
        }
    }
}
