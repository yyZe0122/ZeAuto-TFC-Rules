package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import local.mcmod.rules.InfectedKimberlite;
import net.dries007.tfc.world.feature.vein.VeinFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = VeinFeature.class, remap = false)
abstract class KimberliteVeinMixin {
    @WrapOperation(method = "place(Lnet/minecraft/world/level/WorldGenLevel;Lnet/minecraft/util/RandomSource;IILnet/dries007/tfc/world/feature/vein/IVein;Lnet/dries007/tfc/world/feature/vein/IVeinConfig;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/WorldGenLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z", ordinal = 0))
    private boolean mcmod$placeOre(WorldGenLevel level, BlockPos pos, BlockState ore, int flags, Operation<Boolean> setBlock) {
        return setBlock.call(level, pos, InfectedKimberlite.replace(level, pos, ore), flags);
    }
}
