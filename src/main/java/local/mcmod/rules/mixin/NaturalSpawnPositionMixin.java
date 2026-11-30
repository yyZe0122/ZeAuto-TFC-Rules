package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import local.mcmod.rules.LateSpawns;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NaturalSpawner.SpawnState.class)
abstract class NaturalSpawnPositionMixin {
    @Shadow abstract boolean canSpawnForCategory(MobCategory category, ChunkPos chunk);

    @WrapMethod(method = "canSpawnForCategory")
    private boolean mcmod$allowNaturalPass(MobCategory category, ChunkPos chunk, Operation<Boolean> nativeCheck) {
        if (category != MobCategory.MONSTER) return nativeCheck.call(category, chunk);
        LateSpawns scope = LateSpawns.current();
        if (!scope.inLatePhase() || scope.checkingBonus) return nativeCheck.call(category, chunk);

        // A normal pass keeps native pack spawning, including its group-size behavior.
        scope.extraPass = false;
        if (nativeCheck.call(category, chunk)) return true;
        scope.checkingBonus = true;
        try {
            scope.extraPass = nativeCheck.call(category, chunk);
            return scope.extraPass;
        } finally {
            scope.checkingBonus = false;
        }
    }

    @Inject(method = "canSpawn", at = @At("HEAD"), cancellable = true)
    private void mcmod$checkCandidate(EntityType<?> type, BlockPos pos, ChunkAccess source, CallbackInfoReturnable<Boolean> ci) {
        if (type.getCategory() != MobCategory.MONSTER) return;
        LateSpawns scope = LateSpawns.current();
        if (!scope.extraPass) return;

        // Only passes opened by the higher cap need a site and remaining-budget check.
        ChunkPos target = new ChunkPos(pos);
        if (!scope.eligibleAt(pos, target, source)) {
            ci.setReturnValue(false);
            return;
        }
        scope.checkingBonus = true;
        try {
            if (!canSpawnForCategory(MobCategory.MONSTER, target)) ci.setReturnValue(false);
        } finally {
            scope.checkingBonus = false;
        }
    }
}
