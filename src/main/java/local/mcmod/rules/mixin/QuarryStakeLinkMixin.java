package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.ramp.create_quarry.content.stake.QuarryStakeBlockEntity;
import it.ramp.create_quarry.network.QuarryStakeLinkPacket;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = QuarryStakeLinkPacket.class, remap = false)
abstract class QuarryStakeLinkMixin {
    @WrapOperation(method = "lambda$handle$0", at = @At(value = "INVOKE", target =
        "Lit/ramp/create_quarry/content/stake/QuarryStakeBlockEntity;isLinked()Z"), require = 2, allow = 2)
    private static boolean mcmod$keepExistingPair(QuarryStakeBlockEntity stake, Operation<Boolean> original) {
        if (!original.call(stake)) return false;
        var level = stake.getLevel();
        var partnerPos = stake.getLinkedPos();
        if (!level.dimension().equals(stake.getLinkedDim())) return false;
        // An unloaded partner may still be valid. Only replace a link we can confirm is stale.
        if (!level.hasChunkAt(partnerPos)) return true;
        return level.getBlockEntity(partnerPos) instanceof QuarryStakeBlockEntity partner
            && stake.getBlockPos().equals(partner.getLinkedPos()) && level.dimension().equals(partner.getLinkedDim());
    }

    @Inject(method = "lambda$handle$0", at = @At(value = "INVOKE", ordinal = 1, shift = At.Shift.AFTER, target =
        "Lit/ramp/create_quarry/content/stake/QuarryStakeBlockEntity;link(Lnet/minecraft/core/BlockPos;)V"))
    private static void mcmod$confirmPair(IPayloadContext context, QuarryStakeLinkPacket packet, CallbackInfo ci) {
        context.player().displayClientMessage(Component.translatable("create_quarry.quarry_stake.link_confirmed"), true);
    }
}
