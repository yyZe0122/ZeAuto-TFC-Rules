package local.mcmod.rules.mixin;

import com.github.alexthe666.alexsmobs.world.FeatureLeafcutterAnthill;
import com.github.alexthe666.alexsmobs.config.BiomeConfig;
import local.mcmod.rules.CreatureHabitats;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FeatureLeafcutterAnthill.class, remap = false)
abstract class LeafcutterClimateMixin {
    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void mcmod$localForest(FeaturePlaceContext<NoneFeatureConfiguration> context, CallbackInfoReturnable<Boolean> result) {
        var level = context.level();
        if (CreatureHabitats.tfc(level.getBiome(context.origin())) && !CreatureHabitats.alexAt(BiomeConfig.leafcutter_anthill_spawns, level, context.origin())) result.setReturnValue(false);
    }
}
