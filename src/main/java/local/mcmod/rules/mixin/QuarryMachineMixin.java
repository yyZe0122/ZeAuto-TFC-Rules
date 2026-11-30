package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import it.ramp.create_quarry.content.quarry.QuarryBlockEntity;
import it.ramp.create_quarry.content.quarry.QuarryMode;
import it.ramp.create_quarry.content.stake.QuarryStakeBlockEntity;
import java.util.List;
import local.mcmod.rules.QuarryDrill;
import local.mcmod.rules.QuarrySupports;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = QuarryBlockEntity.class, remap = false)
abstract class QuarryMachineMixin implements QuarryDrill.Carrier {
    @Shadow private ScrollOptionBehaviour<QuarryMode> modeSelector;
    @Shadow FilteringBehaviour filtering;
    @Shadow private void resetCursor() { throw new AssertionError(); }
    @Unique private QuarryDrill mcmod$slot;

    @Override
    public QuarryDrill mcmod$drill() {
        if (mcmod$slot == null) mcmod$slot = new QuarryDrill((QuarryBlockEntity) (Object) this);
        return mcmod$slot;
    }

    @Inject(method = "addBehaviours", at = @At("RETURN"))
    private void mcmod$sortAfterMining(List<BlockEntityBehaviour> behaviours, CallbackInfo ci) {
        behaviours.remove(modeSelector);
        behaviours.remove(filtering);
    }

    @Inject(method = "getMode", at = @At("HEAD"), cancellable = true)
    private void mcmod$openPit(CallbackInfoReturnable<QuarryMode> cir) { cir.setReturnValue(QuarryMode.EXCAVATE); }

    @WrapOperation(method = "tryRelink", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/world/level/Level;getBlockEntity(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/entity/BlockEntity;"))
    private BlockEntity mcmod$loadedStake(Level level, BlockPos pos, Operation<BlockEntity> original) {
        return level.hasChunkAt(pos) ? original.call(level, pos) : null;
    }

    @WrapOperation(method = "tryRelink", at = @At(value = "INVOKE", ordinal = 1, target =
        "Lit/ramp/create_quarry/content/stake/QuarryStakeBlockEntity;isLinked()Z"))
    private boolean mcmod$mutualLink(QuarryStakeBlockEntity stake, Operation<Boolean> original,
            @Local(ordinal = 0) BlockPos first) {
        return original.call(stake) && first.equals(stake.getLinkedPos())
            && stake.getLevel().dimension().equals(stake.getLinkedDim());
    }

    @Inject(method = "tryRelink", at = @At(value = "INVOKE", target =
        "Lit/ramp/create_quarry/content/quarry/QuarryBlockEntity;resetCursor()V"), require = 1, allow = 1)
    private void mcmod$clearChangedArea(CallbackInfoReturnable<?> ci) {
        mcmod$drill().clearCandidate();
    }

    @Inject(method = "resetCursor", at = @At("HEAD"))
    private void mcmod$clearMovedCursor(CallbackInfo ci) {
        var area = ((QuarryBlockEntity) (Object) this).getArea();
        mcmod$drill().discardUnlessAt(new BlockPos(area.minX, area.quarryTopY, area.minZ));
    }

    @Inject(method = "tryRelink", at = @At(value = "FIELD", target =
        "Lit/ramp/create_quarry/content/quarry/QuarryBlockEntity$LinkOutcome;LINKED:Lit/ramp/create_quarry/content/quarry/QuarryBlockEntity$LinkOutcome;"))
    private void mcmod$onNewArea(CallbackInfoReturnable<?> ci) {
        var machine = (QuarryBlockEntity) (Object) this;
        var drill = mcmod$drill();
        if (machine.getLevel() instanceof ServerLevel level && QuarrySupports.get(level).relink(machine, drill)) {
            drill.clearCandidate();
            resetCursor();
        }
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void mcmod$save(CompoundTag tag, HolderLookup.Provider registries, boolean packet, CallbackInfo ci) {
        var slot = mcmod$drill();
        tag.put("McModDrill", slot.serializeNBT(registries));
        tag.putBoolean("McModGroundSupport", slot.supported);
        if (packet) tag.putBoolean("McModWaitingChunk", slot.waitingForChunk);
        else slot.writeCandidate(tag, registries);
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void mcmod$load(CompoundTag tag, HolderLookup.Provider registries, boolean packet, CallbackInfo ci) {
        var slot = mcmod$drill();
        if (tag.contains("McModDrill")) slot.deserializeNBT(registries, tag.getCompound("McModDrill"));
        slot.supported = tag.getBoolean("McModGroundSupport");
        slot.waitingForChunk = tag.getBoolean("McModWaitingChunk");
        if (!packet) slot.readCandidate(tag, registries);
    }

    @Inject(method = "addToGoggleTooltip", at = @At("RETURN"))
    private void mcmod$readout(List<Component> lines, boolean sneaking, CallbackInfoReturnable<Boolean> cir) {
        var slot = mcmod$drill();
        var bit = slot.bit();
        lines.add(bit.isEmpty() ? Component.translatable("mc_mod_rules.quarry.no_bit")
            : Component.translatable("mc_mod_rules.quarry.bit", bit.getHoverName(), bit.getMaxDamage() - bit.getDamageValue(), bit.getMaxDamage()));
        if (slot.waitingForChunk) lines.add(Component.translatable("mc_mod_rules.quarry.waiting_chunk"));
        lines.add(Component.translatable(slot.supported ? "mc_mod_rules.quarry.braced" : "mc_mod_rules.quarry.unbraced"));
    }
}
