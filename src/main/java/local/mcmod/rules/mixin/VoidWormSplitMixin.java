package local.mcmod.rules.mixin;

import com.github.alexthe666.alexsmobs.entity.EntityVoidWorm;
import com.github.alexthe666.alexsmobs.entity.EntityVoidWormPart;
import com.llamalad7.mixinextras.sugar.Local;
import local.mcmod.rules.CombatMobs;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EntityVoidWormPart.class, remap = false)
abstract class VoidWormSplitMixin {
    @Inject(method = "die(Lnet/minecraft/world/damagesource/DamageSource;)V", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
        target = "Lcom/github/alexthe666/alexsmobs/entity/EntityVoidWorm;setSplitFromUuid(Ljava/util/UUID;)V"))
    private void mcmod$divideRemainingHealth(DamageSource source, CallbackInfo ci,
            @Local(index = 2) EntityVoidWorm original, @Local(index = 5) EntityVoidWorm child) {
        CombatMobs.splitWorm(original, child);
    }
}
