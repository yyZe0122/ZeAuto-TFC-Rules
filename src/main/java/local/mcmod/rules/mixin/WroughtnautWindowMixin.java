package local.mcmod.rules.mixin;

import com.bobmowzie.mowziesmobs.server.entity.wroughtnaut.EntityWroughtnaut;
import com.ilexiconn.llibrary.server.animation.Animation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EntityWroughtnaut.class, remap = false)
abstract class WroughtnautWindowMixin {
    @Unique private boolean mcmod$windowHit;
    @Unique private boolean mcmod$resolvingHit;

    @Inject(method = "tick()V", at = @At("RETURN"))
    private void mcmod$resetClosedWindow(CallbackInfo ci) {
        if (!((EntityWroughtnaut) (Object) this).vulnerable) mcmod$windowHit = false;
    }

    @WrapOperation(method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
        at = @At(value = "INVOKE", target = "Lcom/bobmowzie/mowziesmobs/server/entity/wroughtnaut/EntityWroughtnaut;setAnimation(Lcom/ilexiconn/llibrary/server/animation/Animation;)V"))
    private void mcmod$deferClosingWindow(EntityWroughtnaut mob, Animation animation, Operation<Void> original,
                                        @Local(argsOnly = true) DamageSource source) {
        if (mob.level().isClientSide() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            original.call(mob, animation);
    }

    @WrapOperation(method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
        at = @At(value = "INVOKE", ordinal = 0, target = "Lcom/bobmowzie/mowziesmobs/server/entity/MowzieLLibraryEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean mcmod$oneHitPerWindow(EntityWroughtnaut mob, DamageSource source, float amount, Operation<Boolean> original) {
        if (mob.level().isClientSide() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return original.call(mob, source, amount);
        if (mcmod$windowHit || mcmod$resolvingHit || amount <= 0) return false;

        float health = mob.getHealth();
        mcmod$resolvingHit = true;
        boolean damaged;
        try {
            damaged = original.call(mob, source, amount);
        } finally {
            mcmod$resolvingHit = false;
        }
        if (mob.getHealth() < health) {
            mcmod$windowHit = true;
            if (mob.isAlive()) mob.setAnimation(EntityWroughtnaut.NO_ANIMATION);
        }
        return damaged;
    }
}
