package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.fluids.spout.FillingBySpout;
import java.util.List;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = FillingBySpout.class, remap = false)
abstract class HoneyedAppleSpoutMixin {
    @ModifyExpressionValue(method = "fillItem(Lnet/minecraft/world/level/Level;ILnet/minecraft/world/item/ItemStack;Lnet/neoforged/neoforge/fluids/FluidStack;)Lnet/minecraft/world/item/ItemStack;",
        at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/fluids/transfer/FillingRecipe;rollResults(Lnet/minecraft/util/RandomSource;)Ljava/util/List;"))
    private static List<ItemStack> mcmod$keepAppleAge(List<ItemStack> results, @Local(argsOnly = true) ItemStack source) {
        // fillItem returns the first rolled stack and consumes the input immediately after this point.
        if (!results.isEmpty() && AllItems.HONEYED_APPLE.isIn(results.getFirst()) && FoodCapability.has(source)) {
            FoodCapability.updateFoodFromPrevious(source, results.getFirst());
        }
        return results;
    }
}
