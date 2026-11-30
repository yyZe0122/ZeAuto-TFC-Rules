package local.mcmod.rules.mixin;

import net.dries007.tfc.common.blocks.devices.BlastFurnaceBlock;
import net.dries007.tfc.common.blocks.devices.BloomeryBlock;
import net.dries007.tfc.common.items.TFCItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = {BloomeryBlock.class, BlastFurnaceBlock.class}, remap = false)
abstract class FurnaceIgnitionUseMixin {
    @Inject(method = "useItemOn(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/block/state/BlockState;"
        + "Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;"
        + "Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/ItemInteractionResult;",
        at = @At("HEAD"), cancellable = true, require = 1)
    private void mcmod$allowLightingWithoutSneaking(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                    Player player, InteractionHand hand, BlockHitResult hit,
                                                    CallbackInfoReturnable<ItemInteractionResult> cir) {
        if (state.getValue(BlockStateProperties.LIT)) return;
        var tool = hand == InteractionHand.MAIN_HAND && stack.isEmpty() ? player.getOffhandItem() : stack;
        if (tool.is(Items.FLINT_AND_STEEL) || tool.is(TFCItems.FLINT_AND_PYRITE.get()) || tool.is(TFCItems.FIRESTARTER.get())) {
            cir.setReturnValue(ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION);
        }
    }
}
