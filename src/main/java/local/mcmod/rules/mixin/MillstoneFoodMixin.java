package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.simibubi.create.content.kinetics.millstone.MillstoneBlockEntity;
import java.util.List;
import local.mcmod.rules.GrainMilling;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = MillstoneBlockEntity.class, remap = false)
abstract class MillstoneFoodMixin {
    @Inject(method = "process", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V"))
    private void mcmod$saveGrain(CallbackInfo ci, @Local(ordinal = 0) ItemStack input, @Share("grain") LocalRef<ItemStack> saved) {
        saved.set(input.is(GrainMilling.GRAINS) ? input.copyWithCount(1) : ItemStack.EMPTY);
    }

    @ModifyExpressionValue(method = "process", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/kinetics/millstone/MillingRecipe;rollResults(Lnet/minecraft/util/RandomSource;)Ljava/util/List;"))
    private List<ItemStack> mcmod$millFreshness(List<ItemStack> results, @Share("grain") LocalRef<ItemStack> saved) {
        return GrainMilling.carryFood(saved.get(), results);
    }
}
