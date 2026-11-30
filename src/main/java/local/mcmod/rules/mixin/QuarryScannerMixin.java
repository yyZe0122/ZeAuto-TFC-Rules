package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import it.ramp.create_quarry.content.quarry.OreScanner;
import it.ramp.create_quarry.content.quarry.ProcessResult;
import it.ramp.create_quarry.content.quarry.QuarryBlockEntity;
import java.util.List;
import local.mcmod.rules.QuarryDrill;
import local.mcmod.rules.QuarryFluidDelivery;
import local.mcmod.rules.QuarrySupports;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = OreScanner.class, remap = false)
abstract class QuarryScannerMixin {
    @Inject(method = "processPosition", at = @At("HEAD"), cancellable = true)
    private static void mcmod$mayWork(QuarryBlockEntity machine, ServerLevel level, int x, int y, int z,
            CallbackInfoReturnable<ProcessResult> cir) {
        var pos = new BlockPos(x, y, z);
        var drill = QuarryDrill.on(machine);
        drill.waitingForChunk = !level.hasChunkAt(pos);
        drill.validateCandidate(level, pos);
        if (QuarryFluidDelivery.waiting(level, machine.getBlockPos())) cir.setReturnValue(ProcessResult.WAITING_FLUID);
        else if (drill.bit().isEmpty() || drill.waitingForChunk) cir.setReturnValue(ProcessResult.WAITING_ITEM);
    }

    @WrapOperation(method = "processPosition", at = @At(value = "INVOKE", target =
        "Lit/ramp/create_quarry/content/quarry/QuarryFilterBridge;test(Lit/ramp/create_quarry/content/quarry/QuarryBlockEntity;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private static boolean mcmod$wholeLayer(QuarryBlockEntity machine, BlockState state, Operation<Boolean> original) {
        return true;
    }

    @WrapOperation(method = "processPosition", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/world/level/block/Block;getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)Ljava/util/List;"),
        require = 1, allow = 1)
    private static List<ItemStack> mcmod$rollOnce(BlockState state, ServerLevel level, BlockPos pos, BlockEntity blockEntity,
            Entity breaker, ItemStack tool, Operation<List<ItemStack>> original, @Local(argsOnly = true) QuarryBlockEntity machine) {
        return QuarryDrill.on(machine).dropsFor(pos, state, () -> original.call(state, level, pos, blockEntity, breaker, tool));
    }

    @WrapOperation(method = "processPosition", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/server/level/ServerLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"),
        require = 1, allow = 1)
    private static boolean mcmod$bracedCut(ServerLevel level, BlockPos pos, BlockState replacement, int flags,
            Operation<Boolean> original, @Local(argsOnly = true) QuarryBlockEntity machine, @Local(index = 6) BlockState state) {
        if (level.getBlockState(pos) != state) return false;
        boolean changed = QuarrySupports.get(level).setBlockBraced(machine, pos, () ->
            original.call(level, pos, replacement, flags) && level.getBlockState(pos).is(replacement.getBlock())
                && !state.is(replacement.getBlock()));
        if (changed) QuarryDrill.on(machine).cut();
        return changed;
    }

    @Inject(method = "processPosition", slice = @Slice(
        from = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"),
        to = @At(value = "INVOKE", target = "Lit/ramp/create_quarry/content/quarry/QuarryTransferHelper;commitInsertAll(Lit/ramp/create_quarry/content/quarry/QuarryBlockEntity;Lnet/minecraft/server/level/ServerLevel;Ljava/util/List;)V")),
        at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC, target =
            "Lit/ramp/create_quarry/content/quarry/ProcessResult;SKIPPED_EMPTY:Lit/ramp/create_quarry/content/quarry/ProcessResult;"),
        cancellable = true, require = 1, allow = 1)
    private static void mcmod$retryCut(QuarryBlockEntity machine, ServerLevel level, int x, int y, int z,
            CallbackInfoReturnable<ProcessResult> cir, @Local(index = 5) BlockPos pos, @Local(index = 6) BlockState state,
            @Local(index = 10) Block replacement) {
        BlockState current = level.getBlockState(pos);
        if (current != state) QuarryDrill.on(machine).clearCandidate();
        if (current.is(state.getBlock()) || !current.isAir() && !current.is(replacement))
            cir.setReturnValue(ProcessResult.WAITING_ITEM);
    }

    @WrapOperation(method = "processPosition", at = @At(value = "INVOKE", target =
        "Lit/ramp/create_quarry/content/quarry/QuarryTransferHelper;commitInsertAll(Lit/ramp/create_quarry/content/quarry/QuarryBlockEntity;Lnet/minecraft/server/level/ServerLevel;Ljava/util/List;)V"),
        require = 1, allow = 1)
    private static void mcmod$deliverCut(QuarryBlockEntity machine, ServerLevel level, List<ItemStack> drops, Operation<Void> original) {
        original.call(machine, level, drops);
        QuarryDrill.on(machine).clearCandidate();
    }

    @Inject(method = "advanceCursor", at = @At("HEAD"))
    private static void mcmod$discardAtNextPosition(QuarryBlockEntity machine, int minBuildHeight, CallbackInfo ci) {
        QuarryDrill.on(machine).clearCandidate();
    }
}
