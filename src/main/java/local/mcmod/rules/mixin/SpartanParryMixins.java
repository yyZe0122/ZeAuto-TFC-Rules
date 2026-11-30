package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import local.mcmod.rules.CombatEquipment;
import local.mcmod.rules.SurvivalEquipment;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.ItemAbility;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
abstract class SpartanParryDamageMixin {
    @WrapOperation(method = "isDamageSourceBlocked(Lnet/minecraft/world/damagesource/DamageSource;)Z", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/world/entity/LivingEntity;isBlocking()Z"))
    private boolean mcmod$meleeParry(LivingEntity entity, Operation<Boolean> original, DamageSource source) {
        ItemStack stack = entity.getUseItem();
        if (!CombatEquipment.isParryWeapon(stack)) return original.call(entity);
        return !SurvivalEquipment.hidden(stack) && entity.getTicksUsingItem() >= 5
            && !source.is(DamageTypeTags.IS_PROJECTILE)
            && (source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO));
    }
}

@Mixin(Player.class)
abstract class SpartanParryPlayerMixin {
    @WrapOperation(method = "hurtCurrentlyUsedShield(F)V", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/world/item/ItemStack;canPerformAction(Lnet/neoforged/neoforge/common/ItemAbility;)Z"))
    private boolean mcmod$parryWear(ItemStack stack, ItemAbility ability, Operation<Boolean> original) {
        return original.call(stack, ability) || CombatEquipment.isParryWeapon(stack) && !SurvivalEquipment.hidden(stack);
    }

    @WrapWithCondition(method = "blockUsingShield(Lnet/minecraft/world/entity/LivingEntity;)V", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/world/entity/player/Player;disableShield()V"))
    private boolean mcmod$keepParrySeparate(Player player) {
        return !CombatEquipment.isParryWeapon(player.getUseItem());
    }
}
