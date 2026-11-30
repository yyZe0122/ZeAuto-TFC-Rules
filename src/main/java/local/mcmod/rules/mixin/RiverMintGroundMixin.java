package local.mcmod.rules.mixin;

import net.dries007.tfc.common.TFCTags;
import net.mcreator.borninchaosv.block.RiverMintBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = RiverMintBlock.class, remap = false)
abstract class RiverMintGroundMixin extends FlowerBlock {
    @Unique private static final TagKey<Block> mcmod$bank = TagKey.create(Registries.BLOCK,
        ResourceLocation.fromNamespaceAndPath("mc_mod", "bank_sand_and_gravel"));

    protected RiverMintGroundMixin(Holder<MobEffect> effect, float duration, Properties properties) {
        super(effect, duration, properties);
    }

    @Override
    protected boolean mayPlaceOn(BlockState soil, BlockGetter level, BlockPos pos) {
        if (super.mayPlaceOn(soil, level, pos)) return true;
        if (!soil.is(mcmod$bank)) return false;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos edge = pos.relative(side);
            if (level.getFluidState(edge).is(TFCTags.Fluids.ANY_INFINITE_WATER)
                || level.getFluidState(edge.above()).is(TFCTags.Fluids.ANY_INFINITE_WATER)) return true;
        }
        return false;
    }
}
