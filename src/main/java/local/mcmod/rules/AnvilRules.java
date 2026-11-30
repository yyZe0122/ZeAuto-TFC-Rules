package local.mcmod.rules;

import net.dries007.tfc.common.recipes.AnvilRecipe;
import net.dries007.tfc.common.recipes.TFCRecipeTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;

public final class AnvilRules {
    public static final ResourceLocation RAW_IRON_BLOOM = ResourceLocation.fromNamespaceAndPath("tfc", "raw_iron_bloom");
    public static final ResourceLocation REFINED_IRON_BLOOM = ResourceLocation.fromNamespaceAndPath("tfc", "refined_iron_bloom");
    public static final ResourceLocation WROUGHT_IRON_INGOT = ResourceLocation.fromNamespaceAndPath("tfc", "metal/ingot/wrought_iron");

    private AnvilRules() {}

    public static ResourceLocation itemId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem());
    }

    public static boolean startsBloomChain(ResourceLocation inputId, ItemStack result) {
        return RAW_IRON_BLOOM.equals(inputId) && REFINED_IRON_BLOOM.equals(itemId(result));
    }

    /**
     * Only iron blooms qualify. They must be non-weldable, have a single recipe across all tiers,
     * and be on an anvil that meets that recipe's minimum tier.
     */
    public static RecipeHolder<AnvilRecipe> findAutoUniqueRecipe(Level level, ItemStack stack, int anvilTier) {
        var itemId = itemId(stack);
        if (!RAW_IRON_BLOOM.equals(itemId) && !REFINED_IRON_BLOOM.equals(itemId)) return null;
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
