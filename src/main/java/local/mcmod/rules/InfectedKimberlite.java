package local.mcmod.rules;

import net.mcreator.borninchaosv.init.BornInChaosV1ModBlocks;
import net.mcreator.borninchaosv.procedures.GenerationofInfectedDiamondsProProcedure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.RandomSupport;

public final class InfectedKimberlite {
    private static final TagKey<Block> KIMBERLITE = TagKey.create(Registries.BLOCK,
        ResourceLocation.fromNamespaceAndPath("mc_mod", "natural_kimberlite"));

    private InfectedKimberlite() {}

    public static BlockState replace(WorldGenLevel level, BlockPos pos, BlockState ore) {
        if (!ore.is(KIMBERLITE) || level.getLevel().dimension() != Level.OVERWORLD
            || !GenerationofInfectedDiamondsProProcedure.execute(level)) {
            return ore;
        }
        // A position roll leaves TFC's random sequence for the rest of the deposit intact.
        if (Math.floorMod(RandomSupport.mixStafford13(level.getSeed() ^ pos.asLong()), 1000) != 0) {
            return ore;
        }
        return (pos.getY() < 0 ? BornInChaosV1ModBlocks.INFECTED_DEEPSLATE_DIAMOND_ORE
            : BornInChaosV1ModBlocks.INFECTED_DIAMOND_ORE).get().defaultBlockState();
    }
}
