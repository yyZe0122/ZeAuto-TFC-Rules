package local.mcmod.rules;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.dries007.tfc.world.feature.vein.IVein;
import net.dries007.tfc.world.feature.vein.IVeinConfig;
import net.dries007.tfc.world.feature.vein.VeinConfig;
import net.dries007.tfc.world.feature.vein.VeinFeature;
import net.dries007.tfc.world.noise.Metaballs2D;
import net.dries007.tfc.world.noise.Metaballs3D;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public final class TieredVein extends VeinFeature<TieredVein.Config, TieredVein.Deposit> {
    public TieredVein() {
        super(Config.CODEC);
    }

    record Radii(int small, int medium, int large) {
        private static final Codec<Integer> RADIUS = Codec.intRange(1, 128);
        static final Codec<Radii> CODEC = RecordCodecBuilder.create(i -> i.group(
            RADIUS.fieldOf("small").forGetter(Radii::small),
            RADIUS.fieldOf("medium").forGetter(Radii::medium),
            RADIUS.fieldOf("large").forGetter(Radii::large)
        ).apply(i, Radii::new));

        // Width includes the center block. A 1.5x mean width gives an XL radius of (6r+1)/4.
        int extraLargeQuarters() { return 6 * large + 1; }

        int forTier(int tier, RandomSource random) {
            return switch (tier) {
                case 0 -> small;
                case 1 -> medium;
                case 2 -> large;
                default -> (extraLargeQuarters() + random.nextInt(4)) / 4;
            };
        }
    }

    record Config(VeinConfig config, int size, boolean coal, Radii radii) implements IVeinConfig {
        static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
            VeinConfig.CODEC.forGetter(Config::config),
            Codec.intRange(1, 128).fieldOf("size").forGetter(Config::size),
            Codec.BOOL.optionalFieldOf("coal_seam", false).forGetter(Config::coal),
            Radii.CODEC.fieldOf("tier_radii").forGetter(Config::radii)
        ).apply(i, Config::new));

        @Override public int verticalRadius() { return size; }

        @Override public int chunkRadius() {
            int maxRadius = Math.max(Math.max(radii.small, radii.medium), (radii.extraLargeQuarters() + 3) / 4);
            return (maxRadius + 15) / 16;
        }
    }

    @FunctionalInterface
    interface Shape { float chance(int x, int y, int z); }
    record Deposit(BlockPos pos, int radius, int halfHeight, Shape shape) implements IVein {}

    @Override
    protected Deposit createVein(WorldGenerationContext context, int x, int z, RandomSource random, Config config) {
        // TFC seeds this source with the world, ore salt and candidate chunk, even when queried by a neighbour.
        BlockPos pos = defaultPos(x, z, random, config);
        int roll = random.nextInt(10);
        int tier = roll < 1 ? 0 : roll < 4 ? 1 : roll < 8 ? 2 : 3;
        int radius = config.radii.forTier(tier, random);
        float density = config.config.density();
        if (config.coal) {
            int halfHeight = tier + 1;
            Metaballs2D disc = Metaballs2D.simple(random, radius);
            return new Deposit(pos, radius, halfHeight, (dx, dy, dz) -> {
                float sample = (float) disc.sample(dx, dz);
                if (sample <= 1) return 0;
                return density * Mth.clampedMap((float) Math.abs(dy), 0.7f * halfHeight, halfHeight, 1f, 0.4f)
                    * Mth.clampedMap(sample, 2f, 1f, 1f, 0.6f);
            });
        }
        Metaballs3D cluster = Metaballs3D.simple(random, config.size);
        double horizontalScale = (double) config.size / radius;
        return new Deposit(pos, radius, config.size, (dx, dy, dz) ->
            cluster.inside(dx * horizontalScale, dy, dz * horizontalScale) ? density : 0);
    }

    @Override protected BoundingBox getBoundingBox(Config config, Deposit vein) {
        return new BoundingBox(-vein.radius, -vein.halfHeight, -vein.radius, vein.radius, vein.halfHeight, vein.radius);
    }

    @Override protected float getChanceToGenerate(int x, int y, int z, Deposit vein, Config config) {
        return vein.shape.chance(x, y, z);
    }
}
