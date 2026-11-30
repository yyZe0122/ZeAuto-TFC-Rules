package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import local.mcmod.rules.QuarrySupports;
import net.dries007.tfc.common.recipes.LandslideRecipe;
import net.dries007.tfc.util.data.Support;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = LandslideRecipe.class, remap = false)
abstract class QuarryLandslideMixin {
    @Inject(method = "getLandslidePos(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/core/BlockPos;",
        at = @At("HEAD"), cancellable = true)
    private static void mcmod$braceSoil(Level level, BlockPos pos, BlockState state, CallbackInfoReturnable<BlockPos> cir) {
        if (level instanceof ServerLevel server && QuarrySupports.get(server).holds(pos)) cir.setReturnValue(null);
    }

    @Inject(method = "getLandslidePos(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/core/BlockPos;",
        at = @At("RETURN"), cancellable = true)
    private static void mcmod$braceEdge(Level level, BlockPos pos, BlockState state, CallbackInfoReturnable<BlockPos> cir) {
        BlockPos target = cir.getReturnValue();
        if (target != null && level instanceof ServerLevel server) {
            var support = QuarrySupports.get(server);
            if (support.holds(target) || support.holds(target.below())) cir.setReturnValue(null);
        }
    }

    @WrapOperation(method = "getLandslidePos(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Lnet/minecraft/core/BlockPos;",
        at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private static boolean mcmod$skipBracedSide(List<?> directions, Object candidate, Operation<Boolean> original,
            Level level, BlockPos pos, BlockState state) {
        // TFC has already applied the direction before passing the resulting position to List.add.
        BlockPos target = (BlockPos)candidate;
        return !Support.isSupported(level, target) && !Support.isSupported(level, target.below())
            && original.call(directions, candidate);
    }
}
