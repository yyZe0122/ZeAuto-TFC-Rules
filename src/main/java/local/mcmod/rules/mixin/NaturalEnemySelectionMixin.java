package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Optional;
import local.mcmod.rules.NaturalEnemies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedRandomList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NaturalSpawner.class)
abstract class NaturalEnemySelectionMixin {
    @WrapOperation(method = "getRandomSpawnMobAt", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/random/WeightedRandomList;getRandom(Lnet/minecraft/util/RandomSource;)Ljava/util/Optional;"))
    private static Optional<SpawnerData> mcmod$select(WeightedRandomList<SpawnerData> pool, RandomSource random,
            Operation<Optional<SpawnerData>> original, @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) BlockPos pos) {
        return NaturalEnemies.select(level, pos, pool, random);
    }

    @WrapOperation(method = "spawnCategoryForPosition(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/ChunkAccess;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)V"))
    private static void mcmod$countIndividual(ServerLevel level, Entity entity, Operation<Void> original) {
        original.call(level, entity);
        if (level.getEntity(entity.getUUID()) == entity) NaturalEnemies.admitted(level, entity);
    }

    @WrapOperation(method = "spawnMobsForChunkGeneration", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/random/WeightedRandomList;getRandom(Lnet/minecraft/util/RandomSource;)Ljava/util/Optional;"))
    private static Optional<SpawnerData> mcmod$selectWildlife(WeightedRandomList<SpawnerData> pool, RandomSource random,
            Operation<Optional<SpawnerData>> original, @Local(argsOnly = true) ServerLevelAccessor world) {
        return NaturalEnemies.terrain(world.getLevel(),pool,random);
    }

    @WrapOperation(method = "spawnMobsForChunkGeneration", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/ServerLevelAccessor;addFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)V"))
    private static void mcmod$markWildlife(ServerLevelAccessor world, Entity entity, Operation<Void> original) {
        if (NaturalEnemies.active(entity.getType())) entity.getPersistentData().putBoolean(NaturalEnemies.TERRAIN_SPAWN,true);
        original.call(world,entity);
    }
}

@Mixin(targets = "net.minecraft.server.level.ServerLevel$EntityCallbacks")
abstract class NaturalEnemyAdmissionMixin {
    @org.spongepowered.asm.mixin.injection.Inject(method = "onTrackingStart(Lnet/minecraft/world/entity/Entity;)V", at = @At("TAIL"))
    private void mcmod$wildlifeEntered(Entity e, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (e instanceof net.minecraft.world.entity.Mob && e.getPersistentData().getBoolean(NaturalEnemies.TERRAIN_SPAWN) && e.level() instanceof ServerLevel level) {
            e.getPersistentData().remove(NaturalEnemies.TERRAIN_SPAWN);
            NaturalEnemies.admitted(level,e);
        }
    }
}
