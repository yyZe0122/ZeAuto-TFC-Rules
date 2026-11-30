package local.mcmod.rules.mixin;

import net.dries007.tfc.common.component.forge.ForgingCapability;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ForgingCapability.class, remap = false)
abstract class ForgingRemovalMixin {
    @Inject(method = "clearRecipeIfNotWorked", at = @At("RETURN"))
    private static void mcmod$clearWorkedPlan(ItemStack stack, CallbackInfo ci) {
        if (!stack.isEmpty()) {
            var forging = ForgingCapability.get(stack);
            if (forging.getRecipe() != null) forging.setRecipe(null, -1);
        }
    }
}
