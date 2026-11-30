package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import java.util.Set;
import local.mcmod.rules.BeamSupportQuery;
import net.dries007.tfc.util.data.Support;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Support.class, remap = false)
abstract class SupportQueryMixin {
    @Inject(method = "updateMaximumSupportRange()V", at = @At("RETURN"))
    private static void mcmod$cacheSupportRanges(CallbackInfo ci) {
        BeamSupportQuery.refreshRanges(Support.getSupportCheckRange());
    }

    @Inject(method = "isSupported(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Z",
        at = @At("HEAD"), cancellable = true)
    private static void mcmod$scanLoadedSections(BlockGetter world, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (world instanceof Level level) {
            var result = BeamSupportQuery.probeForNativeQuery(level, pos);
            if (result != BeamSupportQuery.Probe.UNKNOWN) cir.setReturnValue(result == BeamSupportQuery.Probe.SUPPORTED);
        }
    }

    @WrapOperation(method = "findUnsupportedPositions(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)Ljava/util/Set;",
        at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/util/data/Support;getMaximumSupportedAreaAround(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)Ljava/lang/Iterable;"))
    private static Iterable<BlockPos> mcmod$scanOrdinaryArea(BlockPos min, BlockPos max, Operation<Iterable<BlockPos>> original,
            BlockGetter world, BlockPos from, BlockPos to, @Share("miningBatch") LocalRef<BeamSupportQuery.Batch> shared) {
        if (world instanceof Level level) {
            var batch = BeamSupportQuery.miningBatch(level, min, max);
            if (batch != null) {
                shared.set(batch);
                return batch.ordinaryArea();
            }
        }
        return original.call(min, max);
    }

    @WrapOperation(method = "findUnsupportedPositions(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)Ljava/util/Set;",
        at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/util/data/Support;get(Lnet/minecraft/world/level/block/state/BlockState;)Lnet/dries007/tfc/util/data/Support;"))
    private static Support mcmod$deferReinforcedRule(BlockState state, Operation<Support> original,
            @Share("miningBatch") LocalRef<BeamSupportQuery.Batch> shared) {
        Support rule = original.call(state);
        var batch = shared.get();
        return batch != null && batch.defers(rule) ? null : rule;
    }

    @Inject(method = "findUnsupportedPositions(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;)Ljava/util/Set;",
        at = @At("RETURN"))
    private static void mcmod$applyReinforcedCoverage(BlockGetter world, BlockPos from, BlockPos to,
            CallbackInfoReturnable<Set<BlockPos>> cir, @Share("miningBatch") LocalRef<BeamSupportQuery.Batch> shared) {
        var batch = shared.get();
        if (batch != null) batch.removeReinforcedCoverage(cir.getReturnValue());
    }
}
