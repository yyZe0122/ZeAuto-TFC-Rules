package local.mcmod.rules.mixin;

import local.mcmod.rules.AnvilJob;
import net.dries007.tfc.common.blockentities.TFCBlockEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TFCBlockEntity.class, remap = false)
abstract class AnvilWorkpieceSyncMixin {
    @Unique private static final String mcmod$VERSION_TAG = "mc_mod_rules:workpiece_version";

    @Inject(method = "getUpdateTag", at = @At("RETURN"))
    private void mcmod$writeWorkpieceVersion(HolderLookup.Provider registries, CallbackInfoReturnable<CompoundTag> cir) {
        if (this instanceof AnvilJob job) {
            cir.getReturnValue().putLong(mcmod$VERSION_TAG, job.mcmod$workpieceVersion());
        }
    }

    @Inject(method = "handleUpdateTag", at = @At("TAIL"))
    private void mcmod$readWorkpieceVersion(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        if (this instanceof AnvilJob job) {
            job.mcmod$syncWorkpieceVersion(tag.getLong(mcmod$VERSION_TAG));
        }
    }

    @Inject(method = "onDataPacket", at = @At("TAIL"))
    private void mcmod$updateWorkpieceVersion(Connection connection, ClientboundBlockEntityDataPacket packet,
            HolderLookup.Provider registries, CallbackInfo ci) {
        if (this instanceof AnvilJob job) {
            var tag = packet.getTag();
            if (tag != null) {
                job.mcmod$syncWorkpieceVersion(tag.getLong(mcmod$VERSION_TAG));
            }
        }
    }
}
