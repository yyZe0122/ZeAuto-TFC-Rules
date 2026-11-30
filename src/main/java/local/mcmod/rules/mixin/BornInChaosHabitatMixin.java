package local.mcmod.rules.mixin;

import net.dries007.tfc.world.chunkdata.ChunkData;
import net.dries007.tfc.world.chunkdata.ForestType;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.neoforged.neoforge.common.Tags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = {
    "net.mcreator.borninchaosv.procedures.GluttonFishPriProcedure",
    "net.mcreator.borninchaosv.procedures.CorpseFishPriProcedure",
    "net.mcreator.borninchaosv.procedures.GadflyPriProcedure",
    "net.mcreator.borninchaosv.procedures.ZombieFishermanPriProcedure",
    "net.mcreator.borninchaosv.procedures.ZombiesinaBarrelNaturalnoieUsloviiePoiavlieniiaSushchnostiProcedure",
    "net.mcreator.borninchaosv.procedures.ZombielumberjackpriProcedure",
    "net.mcreator.borninchaosv.procedures.SpiritGuideSProcedure"
}, remap = false)
abstract class BornInChaosHabitatMixin {
    // Each procedure starts its positive biome alternatives with one of these tags.
    // Keep the surrounding spawn checks and all subsequent native alternatives.
    @Redirect(method = "execute", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/core/Holder;is(Lnet/minecraft/tags/TagKey;)Z", ordinal = 0),
        require = 1, allow = 1)
    private static boolean mcmod$matchesHabitat(Holder<Biome> biome, TagKey<Biome> tag,
            LevelAccessor level, double x, double y, double z) {
        if (biome.is(tag)) return true;
        if (!(level instanceof ServerLevelAccessor server) || server.getLevel().dimension() != Level.OVERWORLD
                || !biome.is(key -> key.location().getNamespace().equals("tfc"))) return false;

        if (tag.equals(BiomeTags.HAS_OCEAN_RUIN_COLD)) {
            return biome.is(Tags.Biomes.IS_OCEAN) || biome.is(Tags.Biomes.IS_DEEP_OCEAN);
        }
        if (tag.equals(BiomeTags.IS_RIVER) || tag.equals(BiomeTags.IS_OCEAN)) {
            return biome.is(Tags.Biomes.IS_RIVER) || biome.is(Tags.Biomes.IS_BEACH) || biome.is(Tags.Biomes.IS_SWAMP)
                || (biome.is(Tags.Biomes.IS_OCEAN) && !biome.is(Tags.Biomes.IS_DEEP_OCEAN));
        }
        if (tag.equals(BiomeTags.IS_FOREST)) {
            var forest = mcmod$forestAt(level, x, z);
            return forest.isPrimary() || forest.isSecondary() || forest.isEdge();
        }
        return tag.equals(BiomeTags.HAS_MINESHAFT_MESA) && (biome.is(Tags.Biomes.IS_DRY)
            || biome.is(Tags.Biomes.IS_BADLANDS) || mcmod$forestAt(level, x, z).isSavanna());
    }

    @Unique
    private static ForestType mcmod$forestAt(LevelAccessor level, double x, double z) {
        var chunk = level.getChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z), ChunkStatus.BIOMES, false);
        return chunk == null ? ForestType.GRASSLAND : ChunkData.get(chunk).getForestType();
    }
}
