package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.equipment.symmetryWand.SymmetryWandItem;
import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import com.simibubi.create.content.kinetics.deployer.DeployerMovementBehaviour;
import java.util.List;
import local.mcmod.rules.ChaosSites;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = EventHooks.class, remap = false)
abstract class ChaosPlaceEventMixin {
    @Inject(method = "onBlockPlace", at = @At("RETURN"))
    private static void mcmod$accepted(Entity entity, BlockSnapshot snapshot, Direction face, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && entity instanceof Player) ChaosSites.placementAccepted(snapshot);
    }

    @Inject(method = "onMultiBlockPlace", at = @At("RETURN"))
    private static void mcmod$acceptedTogether(Entity entity, List<BlockSnapshot> snapshots, Direction face,
            CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && entity instanceof Player) snapshots.forEach(ChaosSites::placementAccepted);
    }
}

@Mixin(value = CommonHooks.class, remap = false)
abstract class ChaosItemPlacementMixin {
    @WrapMethod(method = "onPlaceItemIntoWorld")
    private static InteractionResult mcmod$place(UseOnContext context, Operation<InteractionResult> original) {
        if (!(context.getLevel() instanceof ServerLevel)) return original.call(context);
        return ChaosSites.placementBatch(false, () -> original.call(context));
    }
}

@Mixin(value = SymmetryWandItem.class, remap = false)
abstract class ChaosSymmetryPlacementMixin {
    @WrapMethod(method = "apply")
    private static void mcmod$place(Level level, ItemStack wand, Player player, BlockPos pos, BlockState state,
            Operation<Void> original) {
        if (!(level instanceof ServerLevel)) {
            original.call(level, wand, player, pos, state);
            return;
        }
        ChaosSites.placementBatch(true, () -> {
            original.call(level, wand, player, pos, state);
            return null;
        });
    }

    @WrapMethod(method = "remove")
    private static void mcmod$remove(Level level, ItemStack wand, Player player, BlockPos pos, Operation<Void> original) {
        if (!(level instanceof ServerLevel)) {
            original.call(level, wand, player, pos);
            return;
        }
        ChaosSites.placementBatch(true, () -> {
            original.call(level, wand, player, pos);
            return null;
        });
    }
}

@Mixin(value = DeployerMovementBehaviour.class, remap = false)
abstract class ChaosSchematicPlacementMixin {
    @WrapMethod(method = "activateAsSchematicPrinter")
    private void mcmod$place(MovementContext context, BlockPos pos, DeployerFakePlayer player, Level level, ItemStack item,
            Operation<Void> original) {
        if (!(level instanceof ServerLevel)) {
            original.call(context, pos, player, level, item);
            return;
        }
        ChaosSites.placementBatch(true, () -> {
            original.call(context, pos, player, level, item);
            return null;
        });
    }
}

@Mixin(Level.class)
abstract class ChaosBlockWriteMixin {
    @WrapMethod(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z")
    private boolean mcmod$confirmBreak(BlockPos pos, BlockState state, int flags, int recursion, Operation<Boolean> original) {
        if (!((Object) this instanceof ServerLevel level)) return original.call(pos, state, flags, recursion);
        ChaosSites.beforePlacementWrite(level, pos);
        BlockState before = ChaosSites.beforeBreakWrite(level, pos);
        boolean changed = original.call(pos, state, flags, recursion);
        if (changed && before != null) ChaosSites.committedBreak(level, pos, before);
        return changed;
    }
}

@Mixin(ServerPlayerGameMode.class)
abstract class ChaosPlayerBreakMixin {
    @Shadow protected ServerLevel level;

    @WrapMethod(method = "removeBlock")
    private boolean mcmod$confirmPlayerBreak(BlockPos pos, BlockState state, boolean canHarvest, Operation<Boolean> original) {
        BlockState before = level.getBlockState(pos);
        boolean removed = original.call(pos, state, canHarvest);
        if (removed) ChaosSites.committedBreak(level, pos, before);
        return removed;
    }
}
