package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import local.mcmod.rules.CombatEquipment;
import net.dries007.tfc.ForgeEventHandler;
import net.dries007.tfc.common.component.forge.ForgingBonus;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ForgeEventHandler.class, remap = false)
abstract class ProjectileForgingBonusMixin {
    @WrapOperation(method = "onLivingHurt(Lnet/neoforged/neoforge/event/entity/living/LivingIncomingDamageEvent;)V",
        at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/common/component/forge/ForgingBonus;damage()F"))
    private static float mcmod$ignoreHeldWeaponBonus(ForgingBonus bonus, Operation<Float> original,
                                                    @Local(argsOnly = true) LivingIncomingDamageEvent event) {
        var source = event.getSource();
        var shot = source.getDirectEntity();
        if (CombatEquipment.isStandardBullet(source) || CombatEquipment.hasJavelinSnapshot(shot)
            || CombatEquipment.isManagedArrow(shot)) return 1f;
        return original.call(bonus);
    }
}
