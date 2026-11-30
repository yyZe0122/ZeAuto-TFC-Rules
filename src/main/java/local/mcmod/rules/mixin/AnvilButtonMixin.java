package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import local.mcmod.rules.AnvilJob;
import net.dries007.tfc.common.container.AnvilPlanContainer;
import net.dries007.tfc.common.container.ButtonHandlerContainer;
import net.dries007.tfc.network.ScreenButtonPacket;
import net.dries007.tfc.util.Helpers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ScreenButtonPacket.class, remap = false)
abstract class AnvilButtonMixin {
    @WrapOperation(method = "handle", at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/common/container/ButtonHandlerContainer;onButtonPress(ILnet/minecraft/nbt/CompoundTag;)V"))
    private void mcmod$selectFromMenu(ButtonHandlerContainer menu, int button, CompoundTag data, Operation<Void> press, ServerPlayer player) {
        press.call(menu, button, data);
        if (menu instanceof AnvilPlanContainer plans && data != null && data.contains("recipe", CompoundTag.TAG_STRING)) {
            ((AnvilJob) plans.getBlockEntity()).mcmod$selected(player, Helpers.resourceLocation(data.getString("recipe")));
        }
    }
}
