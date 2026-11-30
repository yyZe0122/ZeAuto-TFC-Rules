package local.mcmod.rules.mixin;

import com.github.ysbbbbbb.kaleidoscopecookery.blockentity.kitchen.ChoppingBoardBlockEntity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.List;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ChoppingBoardBlockEntity.class, remap = false)
abstract class CookeryCuttingMixin {
    @Shadow private ItemStack currentCutStack;

    @ModifyExpressionValue(method = "onPutItem", at = @At(value = "INVOKE",
        target = "Lcom/github/ysbbbbbb/kaleidoscopecookery/crafting/recipe/ChoppingBoardRecipe;getResults()Ljava/util/List;"))
    private List<ItemStack> mcmod$ageCutFood(List<ItemStack> recipeOutputs) {
        // Each board keeps its own results while the food waits to be cut or collected.
        return recipeOutputs.stream()
            .map(output -> FoodCapability.updateFoodFromPrevious(currentCutStack, output.copy()))
            .toList();
    }
}
