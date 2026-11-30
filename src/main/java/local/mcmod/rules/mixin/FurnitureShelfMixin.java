package local.mcmod.rules.mixin;

import com.likegg.tff.blocks.entity.BasicShelfBlockEntity;
import local.mcmod.rules.NestingRules;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BasicShelfBlockEntity.class, remap = false)
abstract class FurnitureShelfMixin {
    @Inject(method = "interactWithShelf", at = @At("HEAD"), cancellable = true)
    private void mcmod$insert(Player player, InteractionHand hand, BlockHitResult hit,
                              CallbackInfoReturnable<ItemInteractionResult> cir) {
        if (NestingRules.blocksStorageInsertion(player.getItemInHand(hand)))
            cir.setReturnValue(ItemInteractionResult.FAIL);
    }
}
