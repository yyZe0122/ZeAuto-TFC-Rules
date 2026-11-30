package local.mcmod.rules.mixin;

import com.github.alexthe666.alexsmobs.config.BiomeConfig;
import com.github.alexthe666.citadel.config.biome.SpawnBiomeData;
import local.mcmod.rules.CreatureHabitats;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BiomeConfig.class, remap = false)
abstract class AlexBiomeMixin {
    @Inject(method = "test(Lorg/apache/commons/lang3/tuple/Pair;Lnet/minecraft/core/Holder;Lnet/minecraft/resources/ResourceLocation;)Z", at = @At("HEAD"), cancellable = true)
    private static void mcmod$terrain(Pair<String, SpawnBiomeData> config, Holder<Biome> biome, ResourceLocation id,
                                      CallbackInfoReturnable<Boolean> result) {
        if (CreatureHabitats.tfc(biome)) result.setReturnValue(CreatureHabitats.alexCandidates(config, biome));
    }
}
