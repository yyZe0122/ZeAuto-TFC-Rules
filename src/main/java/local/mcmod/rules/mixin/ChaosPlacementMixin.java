package local.mcmod.rules.mixin;

import local.mcmod.rules.ChaosSites;
import local.mcmod.rules.GarrisonCapture;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StructureStart.class)
abstract class ChaosPlacementMixin {
    @WrapMethod(method = "placeInChunk")
    private void mcmod$keepWilderness(WorldGenLevel level, StructureManager manager, ChunkGenerator generator,
            RandomSource random, BoundingBox clip, ChunkPos chunk, Operation<Void> place) {
        var start = (StructureStart)(Object)this;
        if (level instanceof WorldGenRegion && ChaosSites.deferred(level, start.getStructure())) return;
        if (start.getPieces().isEmpty()) return;
        var capture = GarrisonCapture.structure(level, start, clip);
        boolean placed = false;
        try {
            place.call(level, manager, generator, random, clip, chunk);
            placed = true;
        } finally { capture.end(placed); }
    }
}
