package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Optional;
import java.util.UUID;
import local.mcmod.rules.Garrisons;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BaseSpawner;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BaseSpawner.class)
abstract class GarrisonCageMixin {
    @Inject(method = "serverTick", at = @At("HEAD"), cancellable = true)
    private void mcmod$ordinaryCage(ServerLevel level, BlockPos pos, CallbackInfo ci) {
        if (Garrisons.ordinaryCage(level,pos)) ci.cancel();
    }
    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;tryAddFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean mcmod$useRoster(ServerLevel level, Entity entity, Operation<Boolean> original, @Local(argsOnly = true) BlockPos pos) {
        // Let the timer and weighted next entry advance, including native bosses in mixed cages.
        return Garrisons.rosterOwns(level,pos,entity) || original.call(level,entity);
    }
}

@Mixin(TrialSpawner.class)
abstract class GarrisonTrialMixin {
    @WrapMethod(method = "spawnMob")
    private Optional<UUID> mcmod$authorize(ServerLevel level, BlockPos pos, Operation<Optional<UUID>> original) {
        if (!Garrisons.allowTrial(level,pos)) return Optional.empty();
        Optional<UUID> added = original.call(level,pos);
        added.ifPresent(id -> Garrisons.trialJoined(level,pos,id));
        return added;
    }
}
