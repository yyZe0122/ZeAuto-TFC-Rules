package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import local.mcmod.rules.CreatureResources;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PiglinAi.class)
abstract class PiglinCurrencyMixin {
    @WrapOperation(method = {"stopHoldingOffHandItem", "wantsToPickup", "canAdmire"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;isPiglinCurrency()Z"))
    private static boolean mcmod$barter(ItemStack offered, Operation<Boolean> original) {
        return offered.is(CreatureResources.item("tfc:gem/emerald"));
    }
}
