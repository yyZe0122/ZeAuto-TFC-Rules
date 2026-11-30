package local.mcmod.rules.mixin;

import com.bobmowzie.mowziesmobs.server.entity.effects.EntityAxeAttack;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import local.mcmod.rules.SpecialAttackCaps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = EntityAxeAttack.class, remap = false)
abstract class WroughtAxeAttackMixin {
    @Unique private static final String HURT =
        "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z";

    @WrapOperation(method = "attackTargetEntityWithCurrentItem(Lnet/minecraft/world/entity/Entity;"
        + "Lnet/minecraft/world/entity/player/Player;FF)V", at = @At(value = "INVOKE", target = HURT),
        require = 1, allow = 1)
    private boolean mcmod$tuneDirectHit(Entity target, DamageSource source, float amount, Operation<Boolean> original) {
        if (source.getEntity() instanceof ServerPlayer player) {
            var axe = (EntityAxeAttack) (Object) this;
            if (axe.getVertical()) source = SpecialAttackCaps.axeSlamSource(axe, player, source);
            else amount = SpecialAttackCaps.axeSweepDamage();
        }
        return original.call(target, source, amount);
    }

    @WrapOperation(method = "tick()V", at = @At(value = "INVOKE", target = HURT, ordinal = 0), require = 1, allow = 1)
    private boolean mcmod$trackPlayerShockwave(Entity target, DamageSource source, float amount, Operation<Boolean> original) {
        var axe = (EntityAxeAttack) (Object) this;
        if (axe.getVertical() && source.getEntity() instanceof ServerPlayer player) {
            source = SpecialAttackCaps.axeSlamSource(axe, player, source);
        }
        return original.call(target, source, amount);
    }
}
