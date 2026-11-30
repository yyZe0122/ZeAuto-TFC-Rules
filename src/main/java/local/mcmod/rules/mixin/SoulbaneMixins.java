package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import java.util.UUID;
import local.mcmod.rules.CombatEquipment;
import local.mcmod.rules.SpecialAttackCaps;
import net.mcreator.borninchaosv.procedures.BurningoutthesoulProcedure;
import net.mcreator.borninchaosv.procedures.SoulStratificationKazhdyiTikVoVriemiaEffiektaProcedure;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BurningoutthesoulProcedure.class, remap = false)
abstract class SoulbaneApplyEffectMixin {
    @Unique private static final String ADD_EFFECT =
        "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z";

    @WrapOperation(method = "execute(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/world/entity/Entity;"
        + "Lnet/minecraft/world/entity/Entity;)V", at = {
            @At(value = "INVOKE", target = ADD_EFFECT, ordinal = 0),
            @At(value = "INVOKE", target = ADD_EFFECT, ordinal = 2)
        }, require = 2, allow = 2)
    private static boolean mcmod$recordSoulbaneOwner(LivingEntity target, MobEffectInstance effect, Operation<Boolean> original,
                                                    @Local(argsOnly = true, ordinal = 1) Entity attacker) {
        boolean applied = original.call(target, effect);
        if (applied) target.getPersistentData().putUUID(CombatEquipment.SOULBANE_OWNER, attacker.getUUID());
        return applied;
    }
}

@Mixin(value = SoulStratificationKazhdyiTikVoVriemiaEffiektaProcedure.class, remap = false)
abstract class SoulbaneDelayedDamageMixin {
    @Unique private static final String TICK =
        "execute(Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V";

    @WrapOperation(method = TICK, at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"),
        require = 1, allow = 1)
    private static boolean mcmod$takeSoulbaneOwner(LivingEntity target, Holder<MobEffect> effect, Operation<Boolean> original,
                                                   @Share("soulbaneOwner") LocalRef<UUID> owner) {
        var data = target.getPersistentData();
        if (data.hasUUID(CombatEquipment.SOULBANE_OWNER)) {
            owner.set(data.getUUID(CombatEquipment.SOULBANE_OWNER));
            data.remove(CombatEquipment.SOULBANE_OWNER);
        }
        return original.call(target, effect);
    }

    @WrapOperation(method = TICK, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),
        require = 1, allow = 1)
    private static boolean mcmod$capSoulbaneDamage(Entity target, DamageSource source, float amount, Operation<Boolean> original,
                                                  @Share("soulbaneOwner") LocalRef<UUID> owner) {
        UUID id = owner.get();
        if (id == null || !(target.level() instanceof ServerLevel level)) return original.call(target, source, amount);
        Entity attacker = level.getEntity(id);
        if (attacker == null) attacker = level.getServer().getPlayerList().getPlayer(id);
        return original.call(target, SpecialAttackCaps.soulbaneSource(source, attacker),
            Math.min(amount, SpecialAttackCaps.soulbaneLimit()));
    }
}
