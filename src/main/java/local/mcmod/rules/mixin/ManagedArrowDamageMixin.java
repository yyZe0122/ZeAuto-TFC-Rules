package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import local.mcmod.rules.CombatEquipment;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractArrow.class)
abstract class ManagedArrowDamageMixin {
    @WrapOperation(method = "onHitEntity(Lnet/minecraft/world/phys/EntityHitResult;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean mcmod$useEnchantedDamage(Entity victim, DamageSource source, float amount,
                                            Operation<Boolean> original, @Local(index = 4) double enchantedDamage) {
        var arrow = (AbstractArrow) (Object) this;
        return original.call(victim, source, CombatEquipment.isManagedArrow(arrow) ? (float) enchantedDamage : amount);
    }
}
