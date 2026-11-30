package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import local.mcmod.rules.GarrisonCapture;
import local.mcmod.rules.Garrisons;
import local.mcmod.rules.NaturalEnemies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.ProgressListener;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.MonsterRoomFeature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MonsterRoomFeature.class)
abstract class GarrisonDungeonMixin {
    @WrapMethod(method = "place")
    private boolean mcmod$room(FeaturePlaceContext<NoneFeatureConfiguration> ctx, Operation<Boolean> original) {
        if (GarrisonCapture.generating(ctx.level())) return original.call(ctx);
        var capture = GarrisonCapture.dungeon(ctx.level(),ctx.origin());
        boolean placed = false;
        try { return placed = original.call(ctx); } finally { capture.end(placed); }
    }
}

@Mixin(StructureTemplate.class)
abstract class GarrisonTemplateMixin {
    @WrapMethod(method = "placeInWorld")
    private boolean mcmod$template(ServerLevelAccessor level, BlockPos pos, BlockPos pivot, StructurePlaceSettings settings,
            RandomSource random, int flags, Operation<Boolean> original) {
        if (!(level instanceof WorldGenLevel world) || GarrisonCapture.generating(level))
            return original.call(level,pos,pivot,settings,random,flags);
        var capture = GarrisonCapture.template(world,pos,((StructureTemplate)(Object)this).getBoundingBox(settings,pos));
        boolean placed = false;
        try { return placed = original.call(level,pos,pivot,settings,random,flags); } finally { capture.end(placed); }
    }
}

@Mixin(WorldGenRegion.class)
abstract class GarrisonRegionMixin {
    @WrapMethod(method = "setBlock")
    private boolean mcmod$authored(BlockPos pos, BlockState state, int flags, int recursion, Operation<Boolean> original) {
        boolean terrain = GarrisonCapture.newTerrainMaterial(this,pos,state);
        boolean placed = original.call(pos,state,flags,recursion);
        if (placed) GarrisonCapture.block(this,pos,state,terrain);
        return placed;
    }
    @Inject(method = "addFreshEntity", at = @At("HEAD"))
    private void mcmod$stamp(Entity e, CallbackInfoReturnable<Boolean> ci) { GarrisonCapture.prepare(this,e); }
    @Inject(method = "addFreshEntity", at = @At("RETURN"))
    private void mcmod$enrol(Entity e, CallbackInfoReturnable<Boolean> ci) {
        if (ci.getReturnValueZ()) GarrisonCapture.joined(this,e);
    }
}

@Mixin(Level.class)
abstract class GarrisonBuildingMixin {
    @WrapMethod(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z")
    private boolean mcmod$placed(BlockPos pos, BlockState state, int flags, int recursion, Operation<Boolean> original) {
        if (!((Object)this instanceof ServerLevel level)) return original.call(pos,state,flags,recursion);
        boolean generating = GarrisonCapture.generating(level);
        boolean terrain = generating && GarrisonCapture.newTerrainMaterial(level,pos,state);
        boolean placed = original.call(pos,state,flags,recursion);
        if (placed) {
            if (generating) GarrisonCapture.block(level,pos,state,terrain);
            else Garrisons.changed(level,pos);
        }
        return placed;
    }
}

@Mixin(ServerLevel.class)
abstract class GarrisonWorldEntityMixin {
    @Inject(method = "save(Lnet/minecraft/util/ProgressListener;ZZ)V", at = @At("HEAD"))
    private void mcmod$settleBeforeSave(ProgressListener progress, boolean flush, boolean skipSave, CallbackInfo ci) {
        Garrisons.flush((ServerLevel)(Object)this);
    }

    @Inject(method = "addFreshEntity", at = @At("HEAD"))
    private void mcmod$stamp(Entity e, CallbackInfoReturnable<Boolean> ci) { GarrisonCapture.prepare(this,e); }
    @Inject(method = "addFreshEntity", at = @At("RETURN"))
    private void mcmod$enrol(Entity e, CallbackInfoReturnable<Boolean> ci) {
        if (!ci.getReturnValueZ()) return;
        if (GarrisonCapture.generating(this)) GarrisonCapture.joined(this,e);
        else if (e instanceof Mob mob && mob.getSpawnType() == MobSpawnType.NATURAL)
            NaturalEnemies.admitted((ServerLevel)(Object)this,e);
    }
}
