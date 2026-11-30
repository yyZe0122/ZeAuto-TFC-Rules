package local.mcmod.rules.mixin;

import com.github.alexthe666.alexsmobs.world.BeachedCachalotWhaleSpawner;
import com.github.alexthe666.citadel.config.biome.SpawnBiomeData;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import local.mcmod.rules.CreatureHabitats;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BeachedCachalotWhaleSpawner.class, remap = false)
abstract class BeachedWhaleClimateMixin {
    @Shadow @Final private ServerLevel world;

    @WrapOperation(method = "func_221244_a", at = @At(value = "INVOKE",
        target = "Lcom/github/alexthe666/alexsmobs/world/AMWorldRegistry;testBiome(Lorg/apache/commons/lang3/tuple/Pair;Lnet/minecraft/core/Holder;)Z"))
    private boolean mcmod$checkCoast(Pair<String, SpawnBiomeData> config, Holder<Biome> biome, Operation<Boolean> original,
                                     @Local(index = 8) BlockPos shore) {
        return CreatureHabitats.tfc(biome) ? CreatureHabitats.alexAt(config, world, shore) : original.call(config, biome);
    }
}
