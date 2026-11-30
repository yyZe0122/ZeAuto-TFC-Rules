package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.deployer.BeltDeployerCallbacks;
import java.util.List;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BeltDeployerCallbacks.class, remap = false)
abstract class SteelDeployerMixin {
    @WrapOperation(method = "activate", at = @At(value = "INVOKE", target =
        "Lcom/simibubi/create/foundation/recipe/RecipeApplier;applyRecipeOn(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/crafting/Recipe;Z)Ljava/util/List;"))
    private static List<ItemStack> mcmod$forgeHeat(Level world, ItemStack input, Recipe<?> recipe, boolean remainder,
            Operation<List<ItemStack>> original) {
        var results = original.call(world, input, recipe, remainder);
        if (results.size() != 1 || !HeatCapability.has(input)) return results;
        ItemStack output = results.getFirst();
        String process = switch (BuiltInRegistries.ITEM.getKey(output.getItem()).toString()) {
            case "tfc:metal/ingot/high_carbon_steel" -> "high_carbon_steel";
            case "tfc:metal/ingot/steel" -> "steel";
            case "tfc:metal/rod/steel" -> "steel_rods";
            case "mc_mod_rules:industrial_steel_ingot" -> "industrial_steel";
            case "mc_mod_rules:tungsten_steel_ingot" -> "tungsten_steel";
            default -> "";
        };
        // Check the selected recipe object without firing a second Deployer recipe search.
        if (!process.isEmpty() && world.getRecipeManager().byKey(
                ResourceLocation.fromNamespaceAndPath("mc_mod", "forge/" + process)).filter(h -> h.value() == recipe).isPresent())
            HeatCapability.setTemperature(output, HeatCapability.getTemperature(input));
        return results;
    }
}
