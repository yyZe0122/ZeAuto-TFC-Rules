package local.mcmod.rules;

import net.dries007.tfc.common.recipes.AnvilRecipe;
import net.dries007.tfc.common.recipes.TFCRecipeTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;

public final class AnvilRules {
    private AnvilRules() {}

    /**
     * Returns the sole anvil recipe when the workpiece cannot be welded and has exactly one forging recipe
     * across all anvil tiers, and the current anvil meets its minimum tier.
     */
    public static RecipeHolder<AnvilRecipe> findAutoUniqueRecipe(Level level, ItemStack stack, int anvilTier) {
        if (stack.isEmpty()) return null;
        for (var holder : level.getRecipeManager().getAllRecipesFor(TFCRecipeTypes.WELDING.get())) {
            var weld = holder.value();
            if (weld.getFirstInput().test(stack) || weld.getSecondInput().test(stack)) return null;
        }
        var all = AnvilRecipe.getAll(level, stack, Integer.MAX_VALUE);
        if (all.size() != 1) return null;
        var only = all.getFirst();
        return only.value().isCorrectTier(anvilTier) ? only : null;
    }
}
