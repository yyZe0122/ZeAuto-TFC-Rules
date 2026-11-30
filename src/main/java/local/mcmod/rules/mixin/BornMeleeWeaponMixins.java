package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import local.mcmod.rules.CombatEquipment;
import net.mcreator.borninchaosv.procedures.SharpenedDarkMetalSwordKoghdaZhivaiaSushchnostPopadaietSPomoshchiuInstrumientaProcedure;
import net.mcreator.borninchaosv.procedures.ShellMacePriUdariePoSushchnostiInstrumientomProcedure;
import net.mcreator.borninchaosv.procedures.SpiritualDividerKoghdaZhivaiaSushchnostPopadaietSPomoshchiuInstrumientaProcedure;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
abstract class BornWeaponPlayerHitMixin {
    @WrapOperation(method = "attack(Lnet/minecraft/world/entity/Entity;)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),
        require = 1, allow = 1)
    private boolean mcmod$addMainHitBonus(Entity target, DamageSource source, float amount, Operation<Boolean> original,
                                          @Local(index = 3) ItemStack weapon, @Local(index = 6) float attackStrengthScale) {
        float bonus = CombatEquipment.specialMeleeBonus(weapon, target) * attackStrengthScale;
        return original.call(target, source, amount + bonus);
    }
}

@Mixin(Mob.class)
abstract class BornWeaponMobHitMixin {
    @WrapOperation(method = "doHurtTarget(Lnet/minecraft/world/entity/Entity;)Z", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),
        require = 1, allow = 1)
    private boolean mcmod$addMainHitBonus(Entity target, DamageSource source, float amount, Operation<Boolean> original) {
        var weapon = ((Mob) (Object) this).getWeaponItem();
        return original.call(target, source, amount + CombatEquipment.specialMeleeBonus(weapon, target));
    }
}

@Mixin(value = ShellMacePriUdariePoSushchnostiInstrumientomProcedure.class, remap = false)
abstract class ShellMaceDamageMixin {
    @WrapOperation(method = "execute(Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"),
        require = 5, allow = 5)
    private static void mcmod$skipDirectHealthSubtraction(LivingEntity target, float health, Operation<Void> original) {}
}

@Mixin(value = SharpenedDarkMetalSwordKoghdaZhivaiaSushchnostPopadaietSPomoshchiuInstrumientaProcedure.class, remap = false)
abstract class SharpenedSwordDamageMixin {
    @WrapOperation(method = "execute(Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;"
        + "Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),
        require = 2, allow = 2)
    private static boolean mcmod$skipExtraDamage(Entity target, DamageSource source, float amount, Operation<Boolean> original) {
        return false;
    }
}

@Mixin(value = SpiritualDividerKoghdaZhivaiaSushchnostPopadaietSPomoshchiuInstrumientaProcedure.class, remap = false)
abstract class SpiritualSwordDamageMixin {
    @WrapOperation(method = "execute(Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;"
        + "Lnet/minecraft/world/entity/Entity;)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),
        require = 1, allow = 1)
    private static boolean mcmod$skipExtraDamage(Entity target, DamageSource source, float amount, Operation<Boolean> original) {
        return false;
    }
}
