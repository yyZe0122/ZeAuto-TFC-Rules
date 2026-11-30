package local.mcmod.rules.mixin;

import local.mcmod.rules.AncientArrays;
import net.blay09.mods.balm.api.Balm;
import net.blay09.mods.waystones.api.Waystone;
import net.blay09.mods.waystones.block.WaystoneBlockBase;
import net.blay09.mods.waystones.block.entity.WaystoneBlockEntityBase;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = WaystoneBlockBase.class, remap = false)
abstract class ArrayInteractionMixin {
    @Shadow protected abstract InteractionResult handleActivation(Level level, BlockPos pos, Player player,
            WaystoneBlockEntityBase blockEntity, Waystone waystone);

    @Inject(method = "useWithoutItem", at = @At("HEAD"), cancellable = true)
    private void mcmod$useCore(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit,
            CallbackInfoReturnable<InteractionResult> cir) {
        if (!AncientArrays.core(state)) return;
        if (level.isClientSide) {
            cir.setReturnValue(InteractionResult.SUCCESS);
            return;
        }
        BlockPos base = AncientArrays.lower(pos, state);
        String reason = AncientArrays.unavailable(level, base);
        if (reason != null) {
            player.displayClientMessage(Component.translatable(reason), true);
            cir.setReturnValue(InteractionResult.CONSUME);
        } else if (level.getBlockEntity(base) instanceof WaystoneBlockEntityBase be) {
            if (!be.getWaystone().isValid()) be.onLoad();
            Waystone station = be.getWaystone();
            if (AncientArrays.shared(station) && player instanceof ServerPlayer visitor) {
                be.getSelectionMenuProvider(visitor).ifPresent(menu -> Balm.getNetworking().openGui(visitor, menu));
                cir.setReturnValue(InteractionResult.SUCCESS);
            } else {
                InteractionResult result = handleActivation(level, base, player, be, station);
                AncientArrays.shareDiscovered(level.getServer(), station);
                cir.setReturnValue(result);
            }
        } else {
            cir.setReturnValue(InteractionResult.PASS);
        }
    }
}
