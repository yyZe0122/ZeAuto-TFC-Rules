package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import local.mcmod.rules.IndustrialMaterials;
import net.chauvedev.woodencog.recipes.heatedRecipes.HeatedProcessingRecipe;
import net.chauvedev.woodencog.recipes.heatedRecipes.output.DynamicProcessingOutput;
import net.chauvedev.woodencog.recipes.heatedRecipes.output.HeatedProcessingOutput;
import net.chauvedev.woodencog.recipes.heatedRecipes.recipes.HeatedCompactingRecipe;
import net.chauvedev.woodencog.recipes.heatedRecipes.recipes.HeatedMixingRecipe;
import net.chauvedev.woodencog.utils.HeatHandlingUtil;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.Tags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Mixin(value = HeatedProcessingRecipe.class, remap = false)
abstract class BasinMetalHeatMixin {
    @WrapOperation(method = "rollResults(Ljava/util/List;Lnet/minecraft/util/RandomSource;Ljava/util/List;)Ljava/util/List;",
        at = @At(value = "INVOKE", target = "Lnet/chauvedev/woodencog/recipes/heatedRecipes/output/DynamicProcessingOutput;rollOutput(Lnet/minecraft/util/RandomSource;)Lnet/minecraft/world/item/ItemStack;"),
        require = 1, allow = 1)
    private ItemStack mcmod$carryMetalHeat(DynamicProcessingOutput<?> output, RandomSource random,
            Operation<ItemStack> original, @Local(argsOnly = true, ordinal = 1) List<ItemStack> consumed) {
        ItemStack result = original.call(output, random);
        // The basin passes an empty list when temperature handling is disabled.
        if (!(output instanceof HeatedProcessingOutput heated) || !heated.getCopyHeat() || consumed.isEmpty()) return result;

        boolean compacting = (Object) this instanceof HeatedCompactingRecipe;
        boolean drillHead = compacting && IndustrialMaterials.isHead(result);
        boolean alloyBillet = (Object) this instanceof HeatedMixingRecipe
            && (result.is(IndustrialMaterials.INDUSTRIAL_BILLET) || result.is(IndustrialMaterials.TUNGSTEN_BILLET)
                || result.is(IndustrialMaterials.CHROMATIC.ingot));
        if (compacting && result.is(TFCTags.Items.DOUBLE_INGOTS)) {
            // Match TFC anvil welding: flux does not contribute a temperature.
            var resultHeat = HeatCapability.get(result);
            if (resultHeat == null) return result;
            for (ItemStack input : consumed) {
                if (input.is(Tags.Items.INGOTS)) resultHeat.setTemperatureIfWarmer(HeatCapability.get(input));
            }
        } else if (drillHead || alloyBillet) {
            // The basin groups used items by slot. WoodenCog's equilibrium calculation weighs each entry once.
            List<ItemStack> ingredients = new ArrayList<>();
            for (ItemStack input : consumed) {
                if (drillHead && !input.is(Tags.Items.INGOTS) && !input.is(TFCTags.Items.SHEETS)) continue;
                ingredients.addAll(Collections.nCopies(input.getCount(), input));
            }
            float temperature = HeatHandlingUtil.computeThermalEquilibrium(ingredients);
            HeatCapability.setTemperature(result, temperature - heated.getCooling());
        }
        return result;
    }
}
