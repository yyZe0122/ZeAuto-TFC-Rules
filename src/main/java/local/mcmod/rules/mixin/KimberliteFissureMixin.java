package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import local.mcmod.rules.InfectedKimberlite;
import net.dries007.tfc.world.feature.FissureFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(value = FissureFeature.class, remap = false)
abstract class KimberliteFissureMixin {
    @WrapOperation(method = "placeFissure",
        slice = @Slice(from = @At(value = "INVOKE", target = "Lnet/dries007/tfc/world/feature/FissureConfig$Decoration;getState(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/util/RandomSource;)Lnet/minecraft/world/level/block/state/BlockState;")),
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/WorldGenLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z", ordinal = 0))
    private static boolean mcmod$placeDecoration(WorldGenLevel level, BlockPos pos, BlockState ore, int flags, Operation<Boolean> setBlock) {
        return setBlock.call(level, pos, InfectedKimberlite.replace(level, pos, ore), flags);
    }
}
