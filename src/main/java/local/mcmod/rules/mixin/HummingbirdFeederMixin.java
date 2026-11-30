package local.mcmod.rules.mixin;

import com.github.alexthe666.alexsmobs.block.BlockHummingbirdFeeder;
import net.dries007.tfc.common.TFCTags;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BlockHummingbirdFeeder.class, remap = false)
abstract class HummingbirdFeederMixin {
    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void mcmod$pour(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<ItemInteractionResult> cir) {
        int contents = state.getValue(BlockHummingbirdFeeder.CONTENTS);
        if ((contents != 0 && contents != 2) || !stack.is(TFCTags.Items.GLASS_BOTTLES)) return;
        var tank = stack.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM);
        if (tank == null) return;
        var water = tank.drain(250, FluidAction.SIMULATE);
        if (water.getAmount() != 250 || !water.is(TFCTags.Fluids.ANY_FRESH_WATER)) return;
        if (!level.isClientSide) {
            if (!player.getAbilities().instabuild) {
                tank.drain(water, FluidAction.EXECUTE);
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, tank.getContainer()));
            }
            level.setBlockAndUpdate(pos, state.setValue(BlockHummingbirdFeeder.CONTENTS, contents + 1));
        }
        cir.setReturnValue(ItemInteractionResult.sidedSuccess(level.isClientSide));
    }
}
