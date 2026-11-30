package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import local.mcmod.rules.CombatMobs;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = {
    "net.mcreator.borninchaosv.procedures.SupremeBonecallerPriObnovlieniiTaktaSushchnostiProcedure",
    "net.mcreator.borninchaosv.procedures.LifestealerPriObnovlieniiTikaSushchnostiProcedure",
    "net.mcreator.borninchaosv.procedures.LordPumpkinheadPriObnovlieniiTikaSushchnostiProcedure",
    "net.mcreator.borninchaosv.procedures.LordPumpkinheadTicProcedure",
    "net.mcreator.borninchaosv.procedures.SerPumpkinheadGProcedure",
    "net.mcreator.borninchaosv.procedures.WithoutHorsePProcedure"
}, remap = false)
abstract class BossPhaseMixin {
    @ModifyExpressionValue(method = "execute(Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/EntityType;spawn(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/MobSpawnType;)Lnet/minecraft/world/entity/Entity;"))
    private static Entity mcmod$phase(Entity result, @Local(argsOnly = true, ordinal = 0) Entity parent) {
        CombatMobs.nextPhase(result, parent);
        return result;
    }
}
