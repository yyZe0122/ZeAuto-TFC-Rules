package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import local.mcmod.rules.ArrayLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class SpawnArrayInteractionMixin {
    @WrapOperation(method = "handleUseItemOn", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;mayInteract(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean mcmod$useSpawnCore(ServerLevel level, Player player, BlockPos pos, Operation<Boolean> original,
            @Local(argsOnly = true) ServerboundUseItemOnPacket packet) {
        return original.call(level, player, pos) || (player.getItemInHand(packet.getHand()).isEmpty()
                && ArrayLayout.isSpawnCore(level, pos) && level.getWorldBorder().isWithinBounds(pos)
                && level.getServer().isUnderSpawnProtection(level, pos, player));
    }
}
