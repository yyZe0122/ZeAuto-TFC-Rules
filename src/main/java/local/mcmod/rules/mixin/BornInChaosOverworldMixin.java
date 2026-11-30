package local.mcmod.rules.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(targets = {
    "net.mcreator.borninchaosv.procedures.BabySkeletonNaturalnoieUsloviiePoiavlieniiaSushchnostiProcedure",
    "net.mcreator.borninchaosv.procedures.BabySpiderSpawnProProcedure",
    "net.mcreator.borninchaosv.procedures.BonescallerNaturalnoieUsloviiePoiavlieniiaSushchnostiProcedure",
    "net.mcreator.borninchaosv.procedures.CorpseflyPriProcedure",
    "net.mcreator.borninchaosv.procedures.DarkVortexSProcedure",
    "net.mcreator.borninchaosv.procedures.DecayingZombieNaturalnoieUsloviiePoiavlieniiaSushchnostiProcedure",
    "net.mcreator.borninchaosv.procedures.DecrepitSkeletonNaturalnoieUsloviiePoiavlieniiaSushchnostiProcedure",
    "net.mcreator.borninchaosv.procedures.DreadHoundSpProcedure",
    "net.mcreator.borninchaosv.procedures.FallenChaosKnightSProcedure",
    "net.mcreator.borninchaosv.procedures.KrampusSpawnProProcedure",
    "net.mcreator.borninchaosv.procedures.LifestealerSpawnProProcedure",
    "net.mcreator.borninchaosv.procedures.MissionarySpawnProProcedure",
    "net.mcreator.borninchaosv.procedures.MotherSpiderSpawnProProcedure",
    "net.mcreator.borninchaosv.procedures.NightmareStalkerNaturalnoieUsloviiePoiavlieniiaSushchnostiProcedure",
    "net.mcreator.borninchaosv.procedures.PhantomCreeperNaturalnoieUsloviiePoiavlieniiaSushchnostiProcedure",
    "net.mcreator.borninchaosv.procedures.RestlessSpiritNaturalnoieUsloviiePoiavlieniiaSushchnostiProcedure",
    "net.mcreator.borninchaosv.procedures.SerPumpkinheadSpavnProcedure",
    "net.mcreator.borninchaosv.procedures.SkeletonBombNaturalnoieUsloviiePoiavlieniiaSushchnostiProcedure",
    "net.mcreator.borninchaosv.procedures.SkeletonThrasherNaturalnoieUsloviiePoiavlieniiaSushchnostiProcedure",
    "net.mcreator.borninchaosv.procedures.SpiritofChaosSpawnProProcedure",
    "net.mcreator.borninchaosv.procedures.ZombieBruiserPriProcedure",
    "net.mcreator.borninchaosv.procedures.ZombieClownNaturalSpavnProcedure",
    "net.mcreator.borninchaosv.procedures.ZombieswithDoorNaturalnoieUsloviiePoiavlieniiaSushchnostiProcedure"
}, remap = false)
abstract class BornInChaosOverworldMixin {
    @ModifyConstant(method = "execute", constant = @Constant(stringValue = "minecraft:is_overworld"), require = 1, allow = 1)
    private static String mcmod$includeTfcBiomes(String original) {
        return "mc_mod:born_in_chaos_overworld";
    }
}
