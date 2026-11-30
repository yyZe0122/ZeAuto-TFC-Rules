package local.mcmod.rules.mixin;

import de.maxhenkel.corpse.Main;
import de.maxhenkel.corpse.entities.CorpseEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CorpseEntity.class, remap = false)
abstract class CorpseExpiryMixin {
    @Unique private static final String mcmod$emptySinceKey = "ZeTFCEmptySince";
    @Unique private long mcmod$emptySince;

    @Unique private void mcmod$trackEmpty(CorpseEntity corpse, long now) {
        if (!corpse.isEmpty()) mcmod$emptySince = 0;
        else if (mcmod$emptySince == 0) mcmod$emptySince = now;
    }

    @Unique private boolean mcmod$expire(CorpseEntity corpse) {
        long now = System.currentTimeMillis();
        long lifetime = Main.SERVER_CONFIG.corpseForceDespawnTime.get() * 50L;
        mcmod$trackEmpty(corpse, now);
        boolean tooOld = lifetime > 0 && now - corpse.getDeath().getTimestamp() >= lifetime;
        boolean emptyTooLong = mcmod$emptySince != 0
            && now - mcmod$emptySince >= Main.SERVER_CONFIG.corpseDespawnTime.get() * 50L;
        if (!tooOld && !emptyTooLong) return false;
        if (corpse.isAlive()) corpse.discard();
        return true;
    }

    // In the pinned release only its tick-based despawn checks follow this server-side call.
    @Inject(method = "tick", at = @At(value = "INVOKE",
        target = "Lde/maxhenkel/corpse/entities/CorpseEntity;setIsSkeleton(Z)V", shift = At.Shift.AFTER), cancellable = true)
    private void mcmod$checkDeadline(CallbackInfo ci) {
        mcmod$expire((CorpseEntity) (Object) this);
        ci.cancel();
    }

    @Inject(method = "interact", at = @At("HEAD"), cancellable = true)
    private void mcmod$checkBeforeLoot(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> result) {
        CorpseEntity corpse = (CorpseEntity) (Object) this;
        if (!corpse.level().isClientSide && mcmod$expire(corpse)) result.setReturnValue(InteractionResult.FAIL);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void mcmod$loadEmptyTime(CompoundTag tag, CallbackInfo ci) {
        mcmod$emptySince = tag.getLong(mcmod$emptySinceKey);
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void mcmod$saveEmptyTime(CompoundTag tag, CallbackInfo ci) {
        mcmod$trackEmpty((CorpseEntity) (Object) this, System.currentTimeMillis());
        if (mcmod$emptySince != 0) tag.putLong(mcmod$emptySinceKey, mcmod$emptySince);
    }
}
