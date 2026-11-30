package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import local.mcmod.rules.SpecialAttackCaps;
import net.mcreator.borninchaosv.entity.PumpkinStaffProjectileEntity;
import net.mcreator.borninchaosv.procedures.PumpkinStaffAtacProcedure;
import net.mcreator.borninchaosv.procedures.PumpkinStaffKoghdaSnariadPopadaietVSushchnostProcedure;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = PumpkinStaffAtacProcedure.class, remap = false)
abstract class PumpkinStaffCastMixin {
    @WrapOperation(method = "execute(Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;"
        + "Lnet/minecraft/world/item/ItemStack;)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"),
        require = 1, allow = 1)
    private static boolean mcmod$markPlayerCast(Level level, Entity entity, Operation<Boolean> original) {
        if (entity instanceof PumpkinStaffProjectileEntity shot && shot.getOwner() instanceof ServerPlayer player) {
            SpecialAttackCaps.markPumpkinCast(shot, player);
        }
        return original.call(level, entity);
    }
}

@Mixin(AbstractArrow.class)
abstract class PumpkinStaffDirectDamageMixin {
    @WrapOperation(method = "onHitEntity(Lnet/minecraft/world/phys/EntityHitResult;)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),
        require = 1, allow = 1)
    private boolean mcmod$markDirectHit(Entity target, DamageSource source, float amount, Operation<Boolean> original) {
        if ((Object) this instanceof PumpkinStaffProjectileEntity shot) {
            source = SpecialAttackCaps.pumpkinDirectSource(shot, source);
        }
        return original.call(target, source, amount);
    }
}

@Mixin(value = PumpkinStaffProjectileEntity.class, remap = false)
abstract class PumpkinStaffProjectileMixin {
    @WrapOperation(method = "onHitEntity(Lnet/minecraft/world/phys/EntityHitResult;)V", at = @At(value = "INVOKE",
        target = "Lnet/mcreator/borninchaosv/procedures/PumpkinStaffKoghdaSnariadPopadaietVSushchnostProcedure;"
            + "execute(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;"
            + "Lnet/minecraft/world/entity/Entity;)V"), require = 1, allow = 1)
    private void mcmod$trackBlastProjectile(LevelAccessor level, Entity target, Entity owner, Operation<Void> original) {
        var shot = (PumpkinStaffProjectileEntity) (Object) this;
        SpecialAttackCaps.withPumpkinBlast(shot, () -> original.call(level, target, owner));
    }
}

@Mixin(value = PumpkinStaffKoghdaSnariadPopadaietVSushchnostProcedure.class, remap = false)
abstract class PumpkinStaffBlastDamageMixin {
    @WrapOperation(method = "execute(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;"
        + "Lnet/minecraft/world/entity/Entity;)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),
        require = 4, allow = 4)
    private static boolean mcmod$markBlastHit(Entity target, DamageSource source, float amount, Operation<Boolean> original,
                                              @Local(argsOnly = true, ordinal = 0) Entity primaryTarget) {
        return original.call(target, SpecialAttackCaps.pumpkinBlastSource(source, target == primaryTarget), amount);
    }
}
