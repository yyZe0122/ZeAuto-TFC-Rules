package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import local.mcmod.rules.CombatEquipment;
import local.mcmod.rules.SurvivalEquipment;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CrossbowItem.class)
abstract class LightCrossbowDamageMixin {
    @WrapOperation(method = "getChargeDuration(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;)I",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;modifyCrossbowChargingTime("
            + "Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;F)F"))
    private static float mcmod$chargeTime(ItemStack stack, LivingEntity user, float seconds, Operation<Float> original) {
        return original.call(stack, user, stack.is(SurvivalEquipment.LIGHT_CROSSBOW.get()) ? CombatEquipment.crossbowChargeSeconds() : seconds);
    }

    @ModifyReturnValue(method = "createProjectile(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;"
        + "Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/entity/projectile/Projectile;",
        at = @At("RETURN"))
    private Projectile mcmod$snapshotArrow(Projectile shot, Level level, LivingEntity shooter,
                                           ItemStack weapon, ItemStack ammo, boolean critical) {
        if (weapon.is(SurvivalEquipment.LIGHT_CROSSBOW.get()))
            CombatEquipment.manageArrow(shot, CombatEquipment.crossbowArrowDamage());
        return shot;
    }
}
