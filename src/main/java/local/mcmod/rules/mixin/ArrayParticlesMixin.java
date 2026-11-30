package local.mcmod.rules.mixin;

import local.mcmod.rules.AncientArrays;
import local.mcmod.rules.ArraySignal;
import net.blay09.mods.waystones.block.WaystoneBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = WaystoneBlock.class, remap = false)
abstract class ArrayParticlesMixin {
    @Inject(method = "animateTick", at = @At("HEAD"), cancellable = true)
    private void mcmod$extinguish(BlockState state, Level level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        if (AncientArrays.core(state) && ArraySignal.visible.filter(AncientArrays.lower(pos, state)::equals).isEmpty()) ci.cancel();
    }
}
