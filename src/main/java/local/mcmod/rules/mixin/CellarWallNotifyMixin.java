package local.mcmod.rules.mixin;

import com.eerussianguy.firmalife.common.FLTags;
import local.mcmod.rules.VesselPreservation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ServerLevel.class, remap = false)
abstract class CellarWallNotifyMixin {
    @Inject(method = "onBlockStateChange(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;)V",
        at = @At("TAIL"))
    private void mcmod$checkChangedInsulation(BlockPos pos, BlockState before, BlockState after, CallbackInfo ci) {
        if (before.is(FLTags.Blocks.CELLAR_INSULATION) != after.is(FLTags.Blocks.CELLAR_INSULATION)) {
            VesselPreservation.queueStationChecks((ServerLevel) (Object) this, pos);
        }
    }
}
