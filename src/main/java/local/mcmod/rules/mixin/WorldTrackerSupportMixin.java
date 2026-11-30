package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.dries007.tfc.util.data.Support;
import net.dries007.tfc.util.tracker.WorldTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = WorldTracker.class, remap = false)
abstract class WorldTrackerSupportMixin {
    @WrapOperation(method = "tick()V",
        at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/common/recipes/CollapseRecipe;collapseBlock(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private boolean mcmod$stopAtBeams(Level level, BlockPos pos, BlockState state, Operation<Boolean> original) {
        return !Support.isSupported(level, pos) && original.call(level, pos, state);
    }
}
