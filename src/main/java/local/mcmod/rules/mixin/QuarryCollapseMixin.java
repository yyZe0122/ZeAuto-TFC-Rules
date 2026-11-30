package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import local.mcmod.rules.QuarrySupports;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.recipes.CollapseRecipe;
import net.dries007.tfc.util.data.Support;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CollapseRecipe.class, remap = false)
abstract class QuarryCollapseMixin {
    @Inject(method = "canStartCollapse(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;)Z",
        at = @At("HEAD"), cancellable = true)
    private static void mcmod$holdRock(LevelAccessor level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (level instanceof ServerLevel server && QuarrySupports.get(server).holds(pos))
            cir.setReturnValue(false);
    }

    @Inject(method = "collapseBlock(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Z",
        at = @At("HEAD"), cancellable = true)
    private static void mcmod$holdPropagation(Level level, BlockPos pos, BlockState state, boolean destroysBelow,
            CallbackInfoReturnable<Boolean> cir) {
        if (level instanceof ServerLevel server) {
            var supports = QuarrySupports.get(server);
            if (supports.holds(pos) || (destroysBelow && supports.holds(pos.below())))
                cir.setReturnValue(false);
        }
    }

    @WrapOperation(method = "startCollapse(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)Z",
        at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/common/recipes/CollapseRecipe;collapseBlock(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Z"))
    private static boolean mcmod$stopAtBeams(Level level, BlockPos pos, BlockState state, boolean destroysBelow,
            Operation<Boolean> original) {
        if (Support.isSupported(level, pos)) return false;
        if (destroysBelow) {
            BlockPos below = pos.below();
            if (level.getBlockState(below).is(TFCTags.Blocks.SUPPORT_BEAMS) || Support.isSupported(level, below)) return false;
        }
        return original.call(level, pos, state, destroysBelow);
    }
}
