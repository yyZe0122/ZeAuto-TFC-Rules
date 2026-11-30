package local.mcmod.rules.mixin;

import com.bobmowzie.mowziesmobs.server.entity.effects.EntityIceBall;
import com.bobmowzie.mowziesmobs.server.entity.effects.EntityIceBreath;
import com.bobmowzie.mowziesmobs.server.entity.effects.EntityPoisonBall;
import com.bobmowzie.mowziesmobs.server.entity.effects.EntitySolarBeam;
import com.bobmowzie.mowziesmobs.server.entity.effects.EntitySunstrike;
import com.bobmowzie.mowziesmobs.server.entity.effects.EntitySuperNova;
import com.github.alexthe666.alexsmobs.misc.AMDamageTypes;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import local.mcmod.rules.CombatEquipment;
import net.dries007.tfc.util.PhysicalDamageType;
import net.dries007.tfc.util.data.EntityDamageResistance;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForgeMod;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = PhysicalDamageType.class, remap = false)
abstract class CombatResistanceMixin {
    @ModifyReturnValue(method = "getResistanceForItem(Lnet/minecraft/world/item/ItemStack;)"
        + "Lnet/dries007/tfc/util/PhysicalDamageType$Multiplier;", at = @At("RETURN"))
    private static PhysicalDamageType.Multiplier mcmod$armor(PhysicalDamageType.Multiplier value, ItemStack stack) {
        return CombatEquipment.resistance(value, stack);
    }

    @Inject(method = "calculateMultiplier(Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/entity/Entity;)F",
        at = @At("HEAD"), cancellable = true)
    private static void mcmod$compositeBullet(DamageSource source, Entity target, CallbackInfoReturnable<Float> cir) {
        if (!CombatEquipment.isStandardBullet(source)) return;

        double piercing = 0, slashing = 0, crushing = 0;
        var entityResistance = EntityDamageResistance.get(target);
        if (entityResistance != null) {
            var resistance = entityResistance.damages();
            piercing = resistance.piercing();
            slashing = resistance.slashing();
            crushing = resistance.crushing();
        }
        if (target instanceof LivingEntity living) {
            for (var stack : living.getArmorSlots()) {
                var resistance = PhysicalDamageType.getResistanceForItem(stack);
                if (resistance == null) continue;
                piercing += resistance.piercing();
                slashing += resistance.slashing();
                crushing += resistance.crushing();
            }
        }
        var mix = CombatEquipment.bulletMix();
        cir.setReturnValue((float) (mix.piercing() * Math.exp(-.01 * piercing)
            + mix.slashing() * Math.exp(-.01 * slashing) + mix.crushing() * Math.exp(-.01 * crushing)));
    }

    @Inject(method = "getTypeForSource(Lnet/minecraft/world/damagesource/DamageSource;)Lnet/dries007/tfc/util/PhysicalDamageType;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/damagesource/DamageSource;getEntity()Lnet/minecraft/world/entity/Entity;"),
        cancellable = true)
    private static void mcmod$nonPhysicalSource(DamageSource source, CallbackInfoReturnable<PhysicalDamageType> cir) {
        var direct = source.getDirectEntity();
        if (source.is(DamageTypes.FREEZE) || source.is(NeoForgeMod.POISON_DAMAGE) || source.is(DamageTypes.WITHER)
            || source.is(DamageTypes.SONIC_BOOM) || source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC)
            || source.is(DamageTypes.DRAGON_BREATH) || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_FREEZING)
            || source.is(DamageTypeTags.IS_LIGHTNING) || source.is(DamageTypeTags.IS_EXPLOSION)
            || source.is(DamageTypeTags.WITCH_RESISTANT_TO) || source.is(AMDamageTypes.FARSEER)
            || direct instanceof EntityIceBreath || direct instanceof EntityIceBall || direct instanceof EntityPoisonBall
            || direct instanceof EntitySolarBeam || direct instanceof EntitySunstrike || direct instanceof EntitySuperNova) {
            cir.setReturnValue(null);
        }
    }
}
