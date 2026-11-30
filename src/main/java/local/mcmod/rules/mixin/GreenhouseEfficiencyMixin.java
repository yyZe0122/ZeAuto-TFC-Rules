package local.mcmod.rules.mixin;

import com.eerussianguy.firmalife.common.blockentities.LargePlanterBlockEntity;
import com.eerussianguy.firmalife.common.util.Mechanics;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.dries007.tfc.common.blockentities.FarmlandBlockEntity.NutrientType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Mechanics.class, remap = false)
abstract class GreenhouseEfficiencyMixin {
    @Unique private static boolean mcmod$stainless(LargePlanterBlockEntity planter) {
        return planter.getTier() >= 20 && planter.isClimateValid();
    }

    @WrapOperation(method = "growthTickStep", at = @At(value = "INVOKE", target = "Lcom/eerussianguy/firmalife/common/blockentities/LargePlanterBlockEntity;drainWater(F)V"))
    private static void mcmod$water(LargePlanterBlockEntity planter, float amount, Operation<Void> original) {
        original.call(planter,mcmod$stainless(planter) ? amount * .5f : amount);
    }

    @WrapOperation(method = "growthTickStep", at = @At(value = "INVOKE", target = "Lcom/eerussianguy/firmalife/common/blockentities/LargePlanterBlockEntity;consumeNutrients(FLnet/dries007/tfc/common/blockentities/FarmlandBlockEntity$NutrientType;)F"), require = 3)
    private static float mcmod$nutrient(LargePlanterBlockEntity planter, float requested, NutrientType type, Operation<Float> original) {
        if (requested <= 0 || !mcmod$stainless(planter)) return original.call(planter,requested,type);
        float charged = original.call(planter,requested * .7f,type);
        return Math.min(requested,charged / .7f);
    }
}
