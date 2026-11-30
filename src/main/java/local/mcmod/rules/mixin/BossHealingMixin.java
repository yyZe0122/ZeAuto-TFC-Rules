package local.mcmod.rules.mixin;

import local.mcmod.rules.CombatMobs;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.world.effect.HealOrHarmMobEffect")
abstract class BossHealingMixin {
    @Inject(method = "applyInstantenousEffect", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;heal(F)V"))
    private void mcmod$creditHealer(Entity direct, Entity healer, LivingEntity target, int amplifier, double strength, CallbackInfo ci) {
        if (target.getHealth() < target.getMaxHealth()) CombatMobs.support(target, healer);
    }
}
