package local.mcmod.rules.mixin;

import net.blay09.mods.waystones.block.WaystoneBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = WaystoneBlock.class, remap = false)
abstract class ArraySilkMixin {
    @Inject(method = "canSilkTouch", at = @At("HEAD"), cancellable = true)
    private void mcmod$retireIdentity(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}
