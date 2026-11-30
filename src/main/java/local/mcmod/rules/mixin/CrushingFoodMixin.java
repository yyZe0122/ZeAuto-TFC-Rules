package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.simibubi.create.content.kinetics.crusher.CrushingWheelControllerBlockEntity;
import java.util.List;
import local.mcmod.rules.GrainMilling;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CrushingWheelControllerBlockEntity.class, remap = false)
abstract class CrushingFoodMixin {
    @Inject(method = "applyRecipe", at = @At(value = "INVOKE",
        target = "Lcom/simibubi/create/content/processing/recipe/ProcessingInventory;clear()V", ordinal = 0))
    private void mcmod$snapshotFood(CallbackInfo ci, @Local(ordinal = 0) ItemStack input, @Share("foodInput") LocalRef<ItemStack> saved) {
        saved.set(GrainMilling.snapshot(input));
    }

    @ModifyExpressionValue(method = "applyRecipe", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/processing/recipe/StandardProcessingRecipe;rollResults(Lnet/minecraft/util/RandomSource;)Ljava/util/List;"))
    private List<ItemStack> mcmod$millFreshness(List<ItemStack> results, @Share("foodInput") LocalRef<ItemStack> saved) {
        return GrainMilling.carryFood(saved.get(), results);
    }
}
