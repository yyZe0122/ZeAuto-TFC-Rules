package local.mcmod.rules.mixin;

import com.eerussianguy.firmalife.common.blockentities.SkepBlockEntity;
import com.eerussianguy.firmalife.common.blocks.bee.SkepBlock;
import local.mcmod.rules.BeeAdvancements;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SkepBlock.class, remap = false)
abstract class SkepHarvestMixin {
    @Inject(method = "useItemOn", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
        target = "Lnet/neoforged/neoforge/items/ItemHandlerHelper;giveItemToPlayer(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)V"))
    private void mcmod$harvest(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<ItemInteractionResult> cir) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof SkepBlockEntity skep
                && skep.getBee().hasQueen()) BeeAdvancements.award(serverPlayer, "safely_harvest_honey");
    }
}
