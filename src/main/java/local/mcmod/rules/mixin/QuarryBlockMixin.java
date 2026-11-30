package local.mcmod.rules.mixin;

import it.ramp.create_quarry.content.quarry.QuarryBlock;
import it.ramp.create_quarry.content.quarry.QuarryBlockEntity;
import local.mcmod.rules.IndustrialMaterials;
import local.mcmod.rules.QuarryDrill;
import local.mcmod.rules.QuarryFluidDelivery;
import local.mcmod.rules.QuarrySupports;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = QuarryBlock.class, remap = false)
abstract class QuarryBlockMixin {
    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void mcmod$service(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<ItemInteractionResult> cir) {
        boolean take = held.isEmpty() && player.isShiftKeyDown() && hand == InteractionHand.MAIN_HAND;
        if (take || IndustrialMaterials.isHead(held)) {
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof QuarryBlockEntity machine) {
                var slot = QuarryDrill.on(machine);
                ItemStack previous = slot.bit();
                slot.setStackInSlot(0, take ? ItemStack.EMPTY : held.copyWithCount(1));
                if (!take && !player.isCreative()) held.shrink(1);
                if (!previous.isEmpty()) player.getInventory().placeItemBackInInventory(previous);
            }
            cir.setReturnValue(ItemInteractionResult.sidedSuccess(level.isClientSide()));
        } else {
            // Let wrench and ordinary item use proceed, without setting the upstream ore filter.
            cir.setReturnValue(ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION);
        }
    }

    @Inject(method = "onRemove", at = @At("HEAD"))
    private void mcmod$decommission(BlockState state, Level level, BlockPos pos, BlockState next, boolean pushed, CallbackInfo ci) {
        if (!(level instanceof ServerLevel server) || next.is(state.getBlock())) return;
        QuarrySupports.get(server).remove(pos);
        if (level.getBlockEntity(pos) instanceof QuarryBlockEntity machine) {
            var slot = QuarryDrill.on(machine);
            slot.clearCandidate();
            ItemStack bit = slot.extractItem(0, 1, false);
            if (!bit.isEmpty()) Block.popResource(level, pos, bit);
        }
        QuarryFluidDelivery.finish(server, pos);
    }
}
