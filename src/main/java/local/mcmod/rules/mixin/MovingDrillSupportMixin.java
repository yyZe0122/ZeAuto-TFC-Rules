package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.kinetics.base.BlockBreakingMovementBehaviour;
import com.simibubi.create.content.kinetics.drill.DrillMovementBehaviour;
import local.mcmod.rules.MovingDrillSupports;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.recipes.CollapseRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlockBreakingMovementBehaviour.class, remap = false)
abstract class MovingDrillSupportMixin {
    @Inject(method = "tickBreaker(Lcom/simibubi/create/content/contraptions/behaviour/MovementContext;)V", at = @At("HEAD"))
    private void mcmod$rememberTravel(MovementContext context, CallbackInfo ci) {
        if ((Object)this instanceof DrillMovementBehaviour && !context.world.isClientSide)
            MovingDrillSupports.rememberTravel(context);
    }

    @Inject(method = "tickBreaker(Lcom/simibubi/create/content/contraptions/behaviour/MovementContext;)V",
        at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/kinetics/base/BlockBreakingMovementBehaviour;getBlockBreakingSpeed(Lcom/simibubi/create/content/contraptions/behaviour/MovementContext;)F"), cancellable = true)
    private void mcmod$installSupport(MovementContext context, CallbackInfo ci,
            @Local(index = 5) BlockPos breakingPos, @Local(index = 8) BlockState stateToBreak) {
        if ((Object)this instanceof DrillMovementBehaviour && MovingDrillSupports.waiting(context, breakingPos, stateToBreak)) {
            context.stall = true;
            ci.cancel();
        }
    }

    @Inject(method = "tickBreaker(Lcom/simibubi/create/content/contraptions/behaviour/MovementContext;)V",
        at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/kinetics/base/BlockBreakingMovementBehaviour;destroyBlock(Lcom/simibubi/create/content/contraptions/behaviour/MovementContext;Lnet/minecraft/core/BlockPos;)V"), cancellable = true)
    private void mcmod$checkActualTarget(MovementContext context, CallbackInfo ci,
            @Local(index = 5) BlockPos breakingPos, @Local(index = 8) BlockState stateToBreak) {
        if ((Object)this instanceof DrillMovementBehaviour && MovingDrillSupports.stopBeforeBreaking(context, breakingPos, stateToBreak)) {
            context.data.putInt("Progress", 9);
            context.stall = true;
            ci.cancel();
        }
    }

    @Inject(method = "tickBreaker(Lcom/simibubi/create/content/contraptions/behaviour/MovementContext;)V",
        at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/kinetics/base/BlockBreakingMovementBehaviour;destroyBlock(Lcom/simibubi/create/content/contraptions/behaviour/MovementContext;Lnet/minecraft/core/BlockPos;)V", shift = At.Shift.AFTER))
    private void mcmod$miningDisturbsRock(MovementContext context, CallbackInfo ci,
            @Local(index = 5) BlockPos breakingPos, @Local(index = 8) BlockState stateToBreak) {
        if ((Object)this instanceof DrillMovementBehaviour && !context.world.isClientSide
                && stateToBreak.is(TFCTags.Blocks.CAN_TRIGGER_COLLAPSE)
                && !context.world.getBlockState(breakingPos).is(stateToBreak.getBlock()))
            CollapseRecipe.tryTriggerCollapse(context.world, breakingPos);
    }
}
