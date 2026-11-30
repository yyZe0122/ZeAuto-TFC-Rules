package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import local.mcmod.rules.FrogClutches;
import local.mcmod.rules.LivestockRules;
import net.dries007.tfc.common.entities.prey.TFCFrog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.behavior.TryLaySpawnOnWaterNearLand;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.frog.Tadpole;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FrogspawnBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TFCFrog.class, remap = false)
abstract class FrogFamiliarityMixin {
    @ModifyVariable(method = "setFamiliarity", at = @At("HEAD"), argsOnly = true)
    private float mcmod$clampFamiliarity(float value) { return Float.isNaN(value) ? 0f : Mth.clamp(value, 0f, 1f); }

    @Inject(method = "finalizeSpawnChildFromBreeding", at = @At("RETURN"))
    private void mcmod$rememberMother(ServerLevel level, Animal partner, AgeableMob child, CallbackInfo ci) {
        if (partner instanceof TFCFrog mate) {
            TFCFrog carrier = (TFCFrog)(Object)this;
            TFCFrog mother = carrier.isMale() ? mate : carrier;
            var data = carrier.getPersistentData();
            if (mother.isMale()) data.remove(FrogClutches.FAMILIARITY);
            else data.putFloat(FrogClutches.FAMILIARITY, LivestockRules.inherited(mother.getFamiliarity(), 0f));
        }
    }

    @Inject(method = "getBreedOffspring", at = @At("RETURN"))
    private void mcmod$selfOffspring(ServerLevel level, AgeableMob partner, CallbackInfoReturnable<AgeableMob> cir) {
        if (partner == (Object)this && cir.getReturnValue() instanceof TFCFrog child)
            child.setFamiliarity(LivestockRules.inherited(((TFCFrog)partner).getFamiliarity(), 0f));
    }

    @Inject(method = "finalizeSpawn", at = @At("RETURN"))
    private void mcmod$finishGrowth(ServerLevelAccessor world, DifficultyInstance difficulty, MobSpawnType reason,
            SpawnGroupData group, CallbackInfoReturnable<SpawnGroupData> cir) {
        if (reason == MobSpawnType.CONVERSION && world instanceof ServerLevel level)
            FrogClutches.get(level).finishGrowth((TFCFrog)(Object)this);
    }
}

@Mixin(TryLaySpawnOnWaterNearLand.class)
abstract class FrogLayMixin {
    @WrapOperation(method = "lambda$create$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private static boolean mcmod$lay(ServerLevel level, BlockPos pos, BlockState state, int flags,
            Operation<Boolean> original, @Local(argsOnly = true) LivingEntity layer) {
        boolean placed = original.call(level, pos, state, flags);
        if (layer instanceof TFCFrog frog && state.is(Blocks.FROGSPAWN)) {
            var data = frog.getPersistentData();
            if (placed && level.getBlockState(pos).is(Blocks.FROGSPAWN))
                FrogClutches.get(level).lay(pos, data.getFloat(FrogClutches.FAMILIARITY));
            data.remove(FrogClutches.FAMILIARITY);
        }
        return placed;
    }
}

@Mixin(FrogspawnBlock.class)
abstract class FrogspawnInheritanceMixin extends Block {
    protected FrogspawnInheritanceMixin(Properties properties) { super(properties); }

    @Override protected void onRemove(BlockState state, Level world, BlockPos pos, BlockState replacement, boolean moving) {
        super.onRemove(state, world, pos, replacement, moving);
        if (world instanceof ServerLevel level && !level.captureBlockSnapshots && !level.restoringBlockSnapshots && !replacement.is(Blocks.FROGSPAWN))
            FrogClutches.get(level).remove(pos);
    }

    @WrapMethod(method = "hatchFrogspawn")
    private void mcmod$hatch(ServerLevel level, BlockPos pos, RandomSource random, Operation<Void> original) {
        FrogClutches.get(level).hatch(level, pos, () -> original.call(level, pos, random));
    }

    @WrapOperation(method = "spawnTadpoles", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean mcmod$tagHatchling(ServerLevel level, Entity tadpole, Operation<Boolean> original) {
        FrogClutches.get(level).tagTadpole(tadpole);
        return original.call(level, tadpole);
    }
}

@Mixin(value = CommonHooks.class, remap = false)
abstract class FrogspawnPlacementMixin {
    @WrapOperation(method = "onPlaceItemIntoWorld", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;onPlace(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)V"))
    private static void mcmod$commitFrogspawnRemoval(BlockState replacement, Level world, BlockPos pos, BlockState previous, boolean moving, Operation<Void> original) {
        if (previous.is(Blocks.FROGSPAWN) && !replacement.is(Blocks.FROGSPAWN) && world instanceof ServerLevel level)
            FrogClutches.get(level).remove(pos);
        original.call(replacement, world, pos, previous, moving);
    }
}

@Mixin(Tadpole.class)
abstract class TadpoleInheritanceMixin {
    @Inject(method = "saveToBucketTag", at = @At("RETURN"))
    private void mcmod$fillBucket(ItemStack bucket, CallbackInfo ci) {
        float value = ((Tadpole)(Object)this).getPersistentData().getFloat(FrogClutches.FAMILIARITY);
        if (value > 0f) CustomData.update(DataComponents.BUCKET_ENTITY_DATA, bucket, tag -> tag.putFloat(FrogClutches.FAMILIARITY, value));
    }

    @Inject(method = "loadFromBucketTag", at = @At("HEAD"))
    private void mcmod$emptyBucket(CompoundTag tag, CallbackInfo ci) {
        if (tag.contains(FrogClutches.FAMILIARITY))
            ((Tadpole)(Object)this).getPersistentData().putFloat(FrogClutches.FAMILIARITY, tag.getFloat(FrogClutches.FAMILIARITY));
    }

    @WrapOperation(method = "setAge", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/animal/frog/Tadpole;ageUp()V"))
    private void mcmod$grow(Tadpole tadpole, Operation<Void> original) {
        if (tadpole.level() instanceof ServerLevel level) FrogClutches.get(level).grow(tadpole, () -> original.call(tadpole));
        else original.call(tadpole);
    }
}
