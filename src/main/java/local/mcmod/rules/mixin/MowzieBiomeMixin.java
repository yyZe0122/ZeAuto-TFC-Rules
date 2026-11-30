package local.mcmod.rules.mixin;

import com.bobmowzie.mowziesmobs.server.world.BiomeChecker;
import com.bobmowzie.mowziesmobs.server.world.spawn.SpawnHandler;
import local.mcmod.rules.CreatureHabitats;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = SpawnHandler.class, remap = false)
abstract class MowzieBiomeMixin {
    @Redirect(method = "addBiomeSpawns", at = @At(value = "INVOKE", target = "Lcom/bobmowzie/mowziesmobs/server/world/BiomeChecker;isBiomeInConfig(Lnet/minecraft/core/Holder;)Z"))
    private static boolean mcmod$terrain(BiomeChecker checker, Holder<Biome> biome) {
        return CreatureHabitats.tfc(biome) ? CreatureHabitats.candidates(biome, checker::isBiomeInConfig) : checker.isBiomeInConfig(biome);
    }
}
