package local.mcmod.rules.mixin;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.dries007.tfc.common.component.forge.ForgingComponent;
import net.minecraft.resources.ResourceLocation;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ForgingComponent.class, remap = false)
abstract class ForgingPlanMixin {
    @ModifyExpressionValue(method = "lambda$static$4", at = @At(value = "INVOKE", ordinal = 1,
        target = "Lcom/mojang/serialization/codecs/PrimitiveCodec;optionalFieldOf(Ljava/lang/String;Ljava/lang/Object;)Lcom/mojang/serialization/MapCodec;"))
    private static MapCodec<Integer> mcmod$unsavedTarget(MapCodec<Integer> target) {
        return MapCodec.unit(-1);
    }

    // The live network codec still sends the selected recipe and target to the anvil screen.
    @ModifyExpressionValue(method = "lambda$static$4", at = @At(value = "INVOKE",
        target = "Lcom/mojang/serialization/Codec;optionalFieldOf(Ljava/lang/String;)Lcom/mojang/serialization/MapCodec;"), require = 1, allow = 1)
    private static MapCodec<Optional<ResourceLocation>> mcmod$unsavedRecipe(MapCodec<Optional<ResourceLocation>> recipe) {
        return MapCodec.unit(Optional.empty());
    }
}
