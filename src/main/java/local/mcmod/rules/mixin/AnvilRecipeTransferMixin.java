package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import local.mcmod.rules.AnvilJob;
import net.dries007.tfc.common.blockentities.AnvilBlockEntity;
import net.dries007.tfc.network.SelectAnvilPlanPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SelectAnvilPlanPacket.class, remap = false)
abstract class AnvilRecipeTransferMixin {
    @WrapOperation(method = "handle", at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/common/blockentities/AnvilBlockEntity;chooseRecipe(Lnet/minecraft/resources/ResourceLocation;)V"))
    private void mcmod$selectFromJei(AnvilBlockEntity anvil, ResourceLocation plan, Operation<Void> select, ServerPlayer player) {
        select.call(anvil, plan);
        ((AnvilJob) anvil).mcmod$selected(player, plan);
    }
}
