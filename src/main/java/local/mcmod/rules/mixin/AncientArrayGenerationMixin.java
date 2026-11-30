package local.mcmod.rules.mixin;

import local.mcmod.rules.AncientArrayGeneration;
import net.dries007.tfc.world.TFCChunkGenerator;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = TFCChunkGenerator.class, remap = false)
abstract class AncientArrayGenerationMixin {
    @Inject(method = "applyBiomeDecoration", at = @At("TAIL"))
    private void mcmod$placeArray(WorldGenLevel level, ChunkAccess chunk, StructureManager structures, CallbackInfo ci) {
        AncientArrayGeneration.decorate(level, chunk);
    }
}
