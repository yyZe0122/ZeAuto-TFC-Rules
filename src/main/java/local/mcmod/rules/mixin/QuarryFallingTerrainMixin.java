package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import local.mcmod.rules.QuarrySupports;
import net.dries007.tfc.client.TFCSounds;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.blocks.rock.IFallableBlock;
import net.dries007.tfc.common.blocks.rock.RockSpikeBlock;
import net.dries007.tfc.common.entities.misc.TFCFallingBlockEntity;
import net.dries007.tfc.common.recipes.CollapseRecipe;
import net.dries007.tfc.common.recipes.LandslideRecipe;
import net.dries007.tfc.util.Helpers;
import net.dries007.tfc.util.data.Support;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TFCFallingBlockEntity.class, remap = false)
abstract class QuarryFallingTerrainMixin {
    @Unique private BlockPos mcmod$placedSpikePos;

    // An already falling block from outside can otherwise break non-sturdy pit-wall terrain on impact.
    @Inject(method = "canFallThrough(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;Lnet/minecraft/world/level/block/state/BlockState;)Z",
        at = @At("RETURN"), cancellable = true)
    private static void mcmod$holdImpact(BlockGetter level, BlockPos pos, BlockState hit, Direction direction,
            BlockState falling, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || hit.isAir()) return;
        if (hit.is(TFCTags.Blocks.SUPPORT_BEAMS) || ((CollapseRecipe.canCollapse(hit) || LandslideRecipe.canLandslide(hit))
                && ((level instanceof ServerLevel server && QuarrySupports.get(server).holds(pos))
                    || Support.isSupported(level, pos)))) cir.setReturnValue(false);
    }

    @Inject(method = "afterPlacementAsBlock(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V",
        at = @At("HEAD"))
    private void mcmod$rememberSpikePlacement(BlockState previous, BlockPos pos, BlockState placed, CallbackInfo ci) {
        // TFC only enters this method after setBlockAndUpdate succeeds.
        if (placed.getBlock() instanceof RockSpikeBlock) mcmod$placedSpikePos = pos.immutable();
    }

    @WrapOperation(method = "tick()V", at = @At(value = "INVOKE",
        target = "Lnet/dries007/tfc/common/blocks/rock/IFallableBlock;onceFinishedFalling(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/item/FallingBlockEntity;)V"))
    private void mcmod$shatterPlacedSpike(IFallableBlock block, Level level, BlockPos impactPos,
            FallingBlockEntity falling, Operation<Void> original) {
        if (!(block instanceof RockSpikeBlock spike)) {
            original.call(block, level, impactPos, falling);
            return;
        }
        BlockPos placedPos = mcmod$placedSpikePos;
        mcmod$placedSpikePos = null;
        if (placedPos != null && level.getBlockState(placedPos).is(spike)) {
            original.call(block, level, placedPos, falling);
        } else {
            Helpers.playSound(level, impactPos, TFCSounds.ROCK_SMASH.get());
        }
    }
}
