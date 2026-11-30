package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import local.mcmod.rules.CombatEquipment;
import net.mcreator.borninchaosv.entity.StaffofBlindnessProjectileEntity;
import net.mcreator.borninchaosv.item.DarkChargeItem;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = DarkChargeItem.class, remap = false)
abstract class DarkChargeProjectileMixin {
    @WrapOperation(method = "releaseUsing(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;I)V",
        at = @At(value = "INVOKE", target = "Lnet/mcreator/borninchaosv/entity/StaffofBlindnessProjectileEntity;shoot("
            + "Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/util/RandomSource;)"
            + "Lnet/mcreator/borninchaosv/entity/StaffofBlindnessProjectileEntity;"))
    private StaffofBlindnessProjectileEntity mcmod$markDarkCharge(Level level, LivingEntity shooter, RandomSource random,
                                                                 Operation<StaffofBlindnessProjectileEntity> original) {
        var shot = original.call(level, shooter, random);
        shot.getPersistentData().putBoolean(CombatEquipment.DARK_CHARGE_SHOT, true);
        return shot;
    }
}
