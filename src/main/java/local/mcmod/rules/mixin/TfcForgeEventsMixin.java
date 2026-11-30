package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import local.mcmod.rules.StoneProjectile;
import net.dries007.tfc.ForgeEventHandler;
import net.dries007.tfc.common.blocks.devices.LampBlock;
import net.dries007.tfc.common.component.forge.ForgingBonus;
import net.dries007.tfc.util.events.StartFireEvent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(value = ForgeEventHandler.class, remap = false)
abstract class TfcForgeEventsMixin {
    @WrapWithCondition(method = "onFireStart(Lnet/dries007/tfc/util/events/StartFireEvent;)V",
        at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/util/events/StartFireEvent;setCanceled(Z)V"),
        slice = @Slice(
            from = @At(value = "FIELD", opcode = Opcodes.GETSTATIC, target = "Lnet/dries007/tfc/common/blockentities/"
                + "TFCBlockEntities;LAMP:Lnet/dries007/tfc/common/blockentities/TFCBlockEntities$Id;"),
            to = @At(value = "FIELD", opcode = Opcodes.GETSTATIC, target = "Lnet/dries007/tfc/common/blocks/"
                + "TFCCandleBlock;LIT:Lnet/minecraft/world/level/block/state/properties/BooleanProperty;")),
        require = 1)
    private static boolean mcmod$checkLampIgnition(StartFireEvent event, boolean canceled) {
        var after = event.getLevel().getBlockState(event.getPos());
        return !event.getState().getValue(LampBlock.LIT) && after.is(event.getState().getBlock()) && after.getValue(LampBlock.LIT);
    }

    @WrapOperation(method = "onLivingHurt(Lnet/neoforged/neoforge/event/entity/living/LivingIncomingDamageEvent;)V",
        at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/common/component/forge/ForgingBonusComponent;"
            + "get(Lnet/minecraft/world/item/ItemStack;)Lnet/dries007/tfc/common/component/forge/ForgingBonus;"),
        require = 1)
    private static ForgingBonus mcmod$keepStoneDamageSnapshot(ItemStack held, Operation<ForgingBonus> original,
                                                              @Local(argsOnly = true) LivingIncomingDamageEvent event) {
        return event.getSource().getDirectEntity() instanceof StoneProjectile ? ForgingBonus.NONE : original.call(held);
    }
}
