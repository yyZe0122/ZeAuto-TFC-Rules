package local.mcmod.rules.mixin;

import com.eerussianguy.firmalife.common.blocks.oven.OvenBottomBlock;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.blocks.devices.BlastFurnaceBlock;
import net.dries007.tfc.common.blocks.devices.BloomeryBlock;
import net.dries007.tfc.common.blocks.devices.LampBlock;
import net.dries007.tfc.common.items.TFCItems;
import net.dries007.tfc.util.events.StartFireEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = StartFireEvent.class, remap = false)
abstract class StartFireRuleMixin {
    @Unique
    private static final String START_FIRE = "startFire(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;"
        + "Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;Lnet/minecraft/world/entity/player/Player;"
        + "Lnet/minecraft/world/item/ItemStack;Lnet/dries007/tfc/util/events/StartFireEvent$FireStrength;D)Z";

    @Inject(method = START_FIRE, at = @At("HEAD"), cancellable = true, require = 1)
    private static void mcmod$awaitServerDeviceResult(Level level, BlockPos pos, BlockState state, Direction face,
                                                     Player player, ItemStack stack, StartFireEvent.FireStrength strength,
                                                     double chance, CallbackInfoReturnable<Boolean> cir) {
        if (level.isClientSide() && mcmod$needsLitState(state)) cir.setReturnValue(false);
    }

    @ModifyExpressionValue(method = START_FIRE, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/material/FluidState;isEmpty()Z"), require = 1)
    private static boolean mcmod$sendPyriteFurnaceEvent(boolean empty, @Local(argsOnly = true) BlockState state,
                                                        @Local(argsOnly = true) ItemStack stack) {
        return empty || (stack.is(TFCItems.FLINT_AND_PYRITE.get()) && mcmod$isFurnace(state)
            && !state.getValue(BlockStateProperties.LIT));
    }

    @ModifyExpressionValue(method = START_FIRE, at = @At(value = "INVOKE",
        target = "Lnet/dries007/tfc/util/events/StartFireEvent;isCanceled()Z"), require = 1)
    private static boolean mcmod$requireActualDeviceIgnition(boolean canceled, @Local(argsOnly = true) Level level,
                                                              @Local(argsOnly = true) BlockPos pos,
                                                              @Local(argsOnly = true) BlockState before) {
        if (!mcmod$needsLitState(before)) return canceled;
        var after = level.getBlockState(pos);
        return !before.getValue(BlockStateProperties.LIT) && after.is(before.getBlock())
            && after.getValue(BlockStateProperties.LIT);
    }

    @ModifyExpressionValue(method = START_FIRE, at = @At(value = "INVOKE",
        target = "Lnet/dries007/tfc/util/events/StartFireEvent;isStrong()Z"), require = 1)
    private static boolean mcmod$allowUnhandledWeakPyrite(boolean strong, @Local(argsOnly = true) BlockState state,
                                                          @Local(argsOnly = true) ItemStack stack) {
        if (mcmod$needsLitState(state)) return false;
        if (stack.is(TFCItems.FLINT_AND_PYRITE.get())) {
            return !state.hasBlockEntity() && !state.hasProperty(BlockStateProperties.LIT)
                && !state.is(TFCBlocks.CHARCOAL_PILE.get());
        }
        return strong;
    }

    @Inject(method = START_FIRE, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/block/state/BlockState;"
            + "isCollisionShapeFullBlock(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;)Z"),
        cancellable = true, require = 1)
    private static void mcmod$stopPyriteBeforeOpenFlame(Level level, BlockPos pos, BlockState state, Direction face,
                                                        Player player, ItemStack stack, StartFireEvent.FireStrength strength,
                                                        double chance, CallbackInfoReturnable<Boolean> cir) {
        if (stack.is(TFCItems.FLINT_AND_PYRITE.get())) cir.setReturnValue(false);
    }

    @WrapOperation(method = "startFireWithSound(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;"
        + "Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;Lnet/minecraft/world/entity/player/Player;"
        + "Lnet/minecraft/world/item/ItemStack;)Z",
        at = @At(value = "INVOKE", ordinal = 0, target = "Lnet/minecraft/world/level/Level;"
            + "playSound(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/sounds/SoundEvent;"
            + "Lnet/minecraft/sounds/SoundSource;FF)V"), require = 1)
    private static void mcmod$broadcastConfirmedDeviceSound(Level level, Player excluded, BlockPos pos, SoundEvent sound,
                                                              SoundSource source, float volume, float pitch,
                                                              Operation<Void> original, @Local(argsOnly = true) BlockState state) {
        original.call(level, mcmod$needsLitState(state) ? null : excluded, pos, sound, source, volume, pitch);
    }

    @Unique
    private static boolean mcmod$needsLitState(BlockState state) {
        return state.getBlock() instanceof LampBlock || state.getBlock() instanceof OvenBottomBlock;
    }

    @Unique
    private static boolean mcmod$isFurnace(BlockState state) {
        return state.getBlock() instanceof BloomeryBlock || state.getBlock() instanceof BlastFurnaceBlock;
    }
}
