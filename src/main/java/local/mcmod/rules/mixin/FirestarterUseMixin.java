package local.mcmod.rules.mixin;

import com.eerussianguy.firmalife.common.blocks.oven.OvenBottomBlock;
import com.llamalad7.mixinextras.sugar.Local;
import net.dries007.tfc.client.TFCSounds;
import net.dries007.tfc.common.blocks.devices.LampBlock;
import net.dries007.tfc.common.items.FirestarterItem;
import net.dries007.tfc.util.events.StartFireEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FirestarterItem.class, remap = false)
abstract class FirestarterUseMixin {
    @Inject(method = "onUseTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;"
        + "Lnet/minecraft/world/item/ItemStack;I)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;isClientSide()Z"),
        cancellable = true, require = 1)
    private void mcmod$settleDeviceIgnition(Level level, LivingEntity user, ItemStack tool, int remaining, CallbackInfo ci,
                                           @Local Player player, @Local BlockHitResult hit, @Local double chance) {
        var pos = hit.getBlockPos();
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof LampBlock || state.getBlock() instanceof OvenBottomBlock)) return;
        ci.cancel();

        if (remaining == 1 && level instanceof ServerLevel server && StartFireEvent.startFire(level, pos, state,
            hit.getDirection(), player, tool, StartFireEvent.FireStrength.STRONG, chance)) {
            if (!player.isCreative()) tool.hurtAndBreak(1, player, LivingEntity.getSlotForHand(player.getUsedItemHand()));
            server.playSound(null, pos, TFCSounds.FIRESTARTER.get(), SoundSource.BLOCKS, .5f, .05f);
            player.stopUsingItem();
        }
    }
}
