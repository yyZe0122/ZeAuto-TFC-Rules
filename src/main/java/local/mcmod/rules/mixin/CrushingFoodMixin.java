package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlockEntity;
import java.util.List;
import local.mcmod.rules.GrainMilling;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = CrushingWheelControllerBlockEntity.class, remap = false)
abstract class CrushingFoodMixin {
    @ModifyExpressionValue(method = "applyRecipe", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/processing/recipe/StandardProcessingRecipe;rollResults(Lnet/minecraft/util/RandomSource;)Ljava/util/List;"))
    private List<ItemStack> mcmod$millFreshness(List<ItemStack> results, @Local(ordinal = 0) ItemStack input) {
        return GrainMilling.carryFood(input, results);
    }
}
