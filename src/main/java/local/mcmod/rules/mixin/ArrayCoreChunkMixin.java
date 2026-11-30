package local.mcmod.rules.mixin;

import local.mcmod.rules.AncientArrays;
import local.mcmod.rules.ArrayCoreProtection;
import net.blay09.mods.waystones.block.WaystoneBlockBase;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
abstract class ArrayCoreChunkMixin {
    @Inject(method = "setBlockState", at = @At("HEAD"), cancellable = true)
    private void mcmod$keepCoreInPlace(BlockPos pos, BlockState replacement, boolean moving, CallbackInfoReturnable<BlockState> cir) {
        LevelChunk chunk = (LevelChunk) (Object) this;
        if (chunk.getLevel().isClientSide()) return;
        BlockState old = chunk.getBlockState(pos);
        if (AncientArrays.core(old) &&
                !(AncientArrays.core(replacement) && replacement.getValue(WaystoneBlockBase.HALF) == old.getValue(WaystoneBlockBase.HALF)) &&
                !ArrayCoreProtection.mayRemove(chunk.getLevel(), pos, old)) cir.setReturnValue(null);
    }
}
