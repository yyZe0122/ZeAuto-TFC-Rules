package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import it.ramp.create_quarry.content.quarry.ProcessResult;
import it.ramp.create_quarry.content.quarry.QuarryBlockEntity;
import java.util.List;
import local.mcmod.rules.QuarryFluidDelivery;
import local.mcmod.rules.QuarryOutputSpace;
import local.mcmod.rules.QuarrySupports;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "it.ramp.create_quarry.content.quarry.QuarryTransferHelper", remap = false)
abstract class QuarryOutputMixin {
    @Inject(method = "simulateInsertAll(Lnet/neoforged/neoforge/items/IItemHandler;Ljava/util/List;)Z",
        at = @At("HEAD"), cancellable = true)
    private static void mcmod$checkOutputSpace(IItemHandler output, List<ItemStack> drops, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(QuarryOutputSpace.canFit(output, drops));
    }

    @WrapOperation(method = {"findNeighborItemHandler", "findNeighborFluidHandler"}, at = @At(value = "INVOKE", target =
        "Lnet/minecraft/server/level/ServerLevel;getCapability(Lnet/neoforged/neoforge/capabilities/BlockCapability;Lnet/minecraft/core/BlockPos;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object mcmod$reserveDrillFeed(ServerLevel level, BlockCapability<?, ?> capability, BlockPos pos,
            Object side, Operation<Object> original) {
        // A hopper directly above the quarry is a drill feed, never a destination for the mined material.
        if (!level.hasChunkAt(pos) || (capability == Capabilities.ItemHandler.BLOCK && side == Direction.DOWN)) return null;
        return original.call(level, capability, pos, side);
    }

    @WrapOperation(method = "tryCollectFluid", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/server/level/ServerLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"),
        require = 1, allow = 1)
    private static boolean mcmod$braceDrain(ServerLevel level, BlockPos pos, BlockState replacement, int flags,
            Operation<Boolean> original, @Local(argsOnly = true) QuarryBlockEntity machine,
            @Local(argsOnly = true) FluidState fluid, @Local(index = 5) BlockState state) {
        if (level.getBlockState(pos) != state || state.getFluidState() != fluid) return false;
        return QuarrySupports.get(level).setBlockBraced(machine, pos, () ->
            original.call(level, pos, replacement, flags) && level.getFluidState(pos).isEmpty());
    }

    @Inject(method = "tryCollectFluid", slice = @Slice(
        from = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"),
        to = @At(value = "INVOKE", ordinal = 1, target = "Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;fill(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)I")),
        at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC, target =
            "Lit/ramp/create_quarry/content/quarry/ProcessResult;SKIPPED_EMPTY:Lit/ramp/create_quarry/content/quarry/ProcessResult;"),
        cancellable = true, require = 1, allow = 1)
    private static void mcmod$retryDrain(QuarryBlockEntity machine, ServerLevel level, BlockPos pos,
            FluidState fluid, CallbackInfoReturnable<ProcessResult> cir) {
        if (!level.getFluidState(pos).isEmpty()) cir.setReturnValue(ProcessResult.WAITING_FLUID);
    }

    @WrapOperation(method = "tryCollectFluid", at = @At(value = "INVOKE", ordinal = 1, target =
        "Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;fill(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)I"),
        require = 1, allow = 1)
    private static int mcmod$retainUndelivered(IFluidHandler tank, FluidStack fluid, FluidAction action, Operation<Integer> original,
            @Local(argsOnly = true) QuarryBlockEntity machine, @Local(argsOnly = true) ServerLevel level) {
        int requested = fluid.getAmount();
        int accepted = original.call(tank, fluid, action);
        int remaining = requested - Math.clamp(accepted, 0, requested);
        if (remaining > 0) QuarryFluidDelivery.retain(level, machine, fluid.copyWithAmount(remaining));
        return accepted;
    }
}
