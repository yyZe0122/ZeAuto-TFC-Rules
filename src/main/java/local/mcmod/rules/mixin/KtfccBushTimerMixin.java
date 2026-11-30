package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.dries007.tfc.common.blockentities.BerryBushBlockEntity;
import net.dries007.tfc.common.blockentities.TFCBlockEntities;
import net.dries007.tfc.common.blocks.plant.fruit.SeasonalPlantBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SeasonalPlantBlock.class, remap = false)
abstract class KtfccBushTimerMixin {
    @WrapOperation(method = "useItemOn(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/ItemInteractionResult;",
        at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/common/blockentities/BerryBushBlockEntity;resetPickedTick(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V"),
        require = 1, allow = 1)
    private void mcmod$resetAddonBushTimer(Level level, BlockPos pos, Operation<Void> original) {
        // KTFCC uses a BerryBushBlockEntity subclass registered as ktfcc:bush.
        if (level.getBlockEntity(pos) instanceof BerryBushBlockEntity bush && bush.getType() != TFCBlockEntities.BERRY_BUSH.get()) {
            if (!level.isClientSide()) bush.resetLastPickedCounter();
        } else {
            original.call(level, pos);
        }
    }
}
