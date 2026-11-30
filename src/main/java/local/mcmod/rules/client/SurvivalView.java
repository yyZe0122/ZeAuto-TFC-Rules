package local.mcmod.rules.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import local.mcmod.rules.SurvivalEquipment;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

@EventBusSubscriber(modid = "mc_mod_rules", value = Dist.CLIENT)
public final class SurvivalView {
    private static IJeiRuntime jei;
    private static Boolean survival;
    private static List<ItemStack> removed = List.of();
    private static final List<Runnable> restoreRecipes = new ArrayList<>();
    private static boolean dirty;
    private static final Map<Recipe<?>, Boolean> hiddenRecipes = new IdentityHashMap<>();

    static void bind(IJeiRuntime runtime) {
        hiddenRecipes.clear();
        jei = runtime;
        survival = null;
        removed = List.of();
        restoreRecipes.clear();
    }

    @SubscribeEvent public static void tags(TagsUpdatedEvent event) {
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.CLIENT_PACKET_RECEIVED) {
            hiddenRecipes.clear();
            dirty = true;
        }
    }

    static boolean unavailable(ItemStack item) {
        var player = Minecraft.getInstance().player;
        return player != null && !player.isCreative() && SurvivalEquipment.hidden(item);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var player = Minecraft.getInstance().player;
        if (jei == null || player == null) return;
        boolean current = !player.isCreative();
        if (!dirty && survival != null && survival == current) return;
        dirty = false;
        survival = current;
        var ingredients = jei.getIngredientManager();
        if (!removed.isEmpty()) ingredients.addIngredientsAtRuntime(VanillaTypes.ITEM_STACK, removed);
        restoreRecipes.forEach(Runnable::run);
        restoreRecipes.clear();
        removed = List.of();
        if (!current) return;
        jei.getRecipeManager().createRecipeCategoryLookup().get().forEach(SurvivalView::hideRecipes);
        removed = ingredients.getAllIngredients(VanillaTypes.ITEM_STACK).stream().filter(SurvivalEquipment::hidden).toList();
        if (!removed.isEmpty()) ingredients.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, removed);
    }

    public static boolean unavailableRecipe(Recipe<?> recipe) {
        var client = Minecraft.getInstance();
        if (client.player == null || client.player.isCreative()) return false;
        return hiddenRecipes.computeIfAbsent(recipe, SurvivalView::hiddenRecipe);
    }

    private static boolean hiddenRecipe(Recipe<?> recipe) {
        var result = recipe.getResultItem(Minecraft.getInstance().level.registryAccess());
        if (!result.isEmpty() && SurvivalEquipment.hidden(result)) return true;
        return recipe.getIngredients().stream().anyMatch(ingredient -> {
            var choices = ingredient.getItems();
            if (choices.length == 0) return ingredient.isSimple() && !ingredient.isEmpty();
            return Arrays.stream(choices).allMatch(SurvivalEquipment::hidden);
        });
    }

    private static boolean allUnavailable(List<ITypedIngredient<?>> ingredients) {
        return !ingredients.isEmpty() && ingredients.stream().allMatch(ingredient ->
            ingredient.getItemStack().map(SurvivalEquipment::hidden).orElse(false));
    }

    private static <T> void hideRecipes(IRecipeCategory<T> category) {
        var type = category.getRecipeType();
        var manager = jei.getRecipeManager();
        var hidden = manager.createRecipeLookup(type).get().filter(entry -> {
            Object value = entry instanceof RecipeHolder<?> holder ? holder.value() : entry;
            if (value instanceof Recipe<?> recipe) return unavailableRecipe(recipe);
            var slots = manager.getRecipeIngredients(category, entry);
            return allUnavailable(slots.getIngredients(RecipeIngredientRole.OUTPUT))
                || allUnavailable(slots.getIngredients(RecipeIngredientRole.INPUT));
        }).toList();
        if (!hidden.isEmpty()) {
            manager.hideRecipes(type, hidden);
            restoreRecipes.add(() -> manager.unhideRecipes(type, hidden));
        }
    }
}
