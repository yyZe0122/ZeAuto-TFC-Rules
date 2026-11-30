package local.mcmod.rules.mixin;

import local.mcmod.rules.QuarrySupports;
import net.dries007.tfc.common.blocks.rock.RockSpikeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = RockSpikeBlock.class, remap = false)
abstract class RockSpikeSupportMixin {
    @Inject(method = "checkForPossibleCollapse(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Z)V",
        at = @At("HEAD"), cancellable = true)
    private void mcmod$holdRockSpike(BlockState state, ServerLevel level, BlockPos pos, boolean checkNeighbors,
            CallbackInfo ci) {
        if (QuarrySupports.get(level).holds(pos)) ci.cancel();
    }
}
