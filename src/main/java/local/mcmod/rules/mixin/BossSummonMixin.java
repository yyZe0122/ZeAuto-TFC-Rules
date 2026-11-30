package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import local.mcmod.rules.CombatMobs;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = {
    "net.mcreator.borninchaosv.procedures.TransmutingElixirclicProcedure",
    "net.mcreator.borninchaosv.procedures.TransmutingElixirPriShchielchkiePKMPoBlokuProcedure",
    "net.mcreator.borninchaosv.procedures.InfernalEvilPumpkinSKoghdaBlokRazrushienIghrokomProcedure",
    "net.mcreator.borninchaosv.procedures.SpiritualGingerbreadPriZaviershieniiIspolzovaniiaProcedure"
}, remap = false)
abstract class BossSummonMixin {
    @ModifyExpressionValue(method = "execute*", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/EntityType;spawn(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/MobSpawnType;)Lnet/minecraft/world/entity/Entity;"))
    private static Entity mcmod$challenge(Entity result) { CombatMobs.summoned(result); return result; }
}
