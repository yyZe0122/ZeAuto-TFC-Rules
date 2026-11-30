package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlockEntity;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingInput;
import com.simibubi.create.content.kinetics.crafter.RecipeGridHandler.GroupedItems;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import local.mcmod.rules.PackCraftingRecipes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = MechanicalCrafterBlockEntity.class, remap = false)
abstract class MechanicalCasingMixin {
    @Unique private static final ResourceLocation mcmod$waterCasing =
        ResourceLocation.fromNamespaceAndPath("fluidlogistics", "water_containing_copper_casing");
    @Shadow protected GroupedItems groupedItems;

    // Create normally collects the item's default remainder, bypassing the recipe.
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
        target = "Ljava/util/Collection;forEach(Ljava/util/function/Consumer;)V"), require = 1, allow = 1)
    private void mcmod$returnWaterContainers(Collection<ItemStack> grid, Consumer<ItemStack> collect, Operation<Void> original,
            @Local ItemStack result, @Local List<ItemStack> containers) {
        var crafter = (MechanicalCrafterBlockEntity)(Object)this;
        if (mcmod$waterCasing.equals(BuiltInRegistries.ITEM.getKey(result.getItem())) && !crafter.isVirtual()) {
            var input = MechanicalCraftingInput.of(groupedItems);
            var level = crafter.getLevel();
            var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level);
            if (recipe.isPresent() && recipe.get().value() instanceof PackCraftingRecipes.WaterCasing casing) {
                for (var remainder : casing.getRemainingItems(input))
                    if (!remainder.isEmpty()) containers.add(remainder);
                return;
            }
        }
        original.call(grid, collect);
    }
}
