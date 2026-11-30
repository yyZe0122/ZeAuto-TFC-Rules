package local.mcmod.rules.client;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import local.mcmod.rules.SurvivalEquipment;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.library.gui.recipes.supplier.builder.IngredientSlotBuilder;
import mezz.jei.library.gui.recipes.supplier.builder.IngredientSupplierBuilder;
import mezz.jei.neoforge.platform.RecipeHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SmithingRecipe;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.SmithingTrimRecipe;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import org.slf4j.Logger;

@EventBusSubscriber(modid = "mc_mod_rules", value = Dist.CLIENT)
public final class SurvivalView {
    private static final Logger LOGGER = LogUtils.getLogger();
    // This helper reads the six smithing fields exposed by JEI's NeoForge access transformer.
    private static final RecipeHelper SMITHING_INGREDIENTS = new RecipeHelper();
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
        jei.getRecipeManager().createRecipeCategoryLookup().get().toList().forEach(SurvivalView::hideRecipes);
        removed = ingredients.getAllIngredients(VanillaTypes.ITEM_STACK).stream().filter(SurvivalEquipment::hidden).toList();
        if (!removed.isEmpty()) ingredients.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, removed);
    }

    public static boolean unavailableRecipe(Recipe<?> recipe) {
        var client = Minecraft.getInstance();
        if (client.player == null || client.player.isCreative()) return false;
        return hiddenRecipes.computeIfAbsent(recipe, SurvivalView::hiddenRecipe);
    }

    private static boolean hiddenRecipe(Recipe<?> recipe) {
        if (recipe instanceof SmithingTrimRecipe trim) return hiddenSmithingInputs(trim);
        var result = recipe.getResultItem(Minecraft.getInstance().level.registryAccess());
        if (!result.isEmpty() && SurvivalEquipment.hidden(result)) return true;
        if (recipe instanceof SmithingTransformRecipe transform) return hiddenSmithingInputs(transform);
        return recipe.getIngredients().stream().anyMatch(ingredient -> {
            var choices = ingredient.getItems();
            if (choices.length == 0) return ingredient.isSimple() && !ingredient.isEmpty();
            return Arrays.stream(choices).allMatch(SurvivalEquipment::hidden);
        });
    }

    private static boolean hiddenSmithingInputs(SmithingRecipe recipe) {
        return Stream.of(SMITHING_INGREDIENTS.getTemplate(recipe), SMITHING_INGREDIENTS.getBase(recipe),
            SMITHING_INGREDIENTS.getAddition(recipe)).anyMatch(SurvivalView::noVisibleSmithingChoice);
    }

    private static boolean noVisibleSmithingChoice(Ingredient ingredient) {
        return Arrays.stream(ingredient.getItems()).noneMatch(stack -> !stack.isEmpty() && !SurvivalEquipment.hidden(stack));
    }

    private static boolean allUnavailable(List<ITypedIngredient<?>> ingredients) {
        return !ingredients.isEmpty() && ingredients.stream().allMatch(ingredient ->
            ingredient != null && ingredient.getItemStack().map(SurvivalEquipment::hidden).orElse(false));
    }

    private static <T> void hideRecipes(IRecipeCategory<T> category) {
        var type = category.getRecipeType();
        var manager = jei.getRecipeManager();
        var catalysts = manager.createRecipeCatalystLookup(type).includeHidden().get().toList();
        if (allUnavailable(catalysts)) {
            manager.hideRecipeCategory(type);
            restoreRecipes.add(() -> manager.unhideRecipeCategory(type));
            return;
        }
        var hidden = manager.createRecipeLookup(type).get().filter(entry -> {
            Object value = entry instanceof RecipeHolder<?> holder ? holder.value() : entry;
            if (value instanceof Recipe<?> recipe) return unavailableRecipe(recipe);
            return hiddenLayout(category, entry);
        }).toList();
        if (!hidden.isEmpty()) {
            manager.hideRecipes(type, hidden);
            restoreRecipes.add(() -> manager.unhideRecipes(type, hidden));
        }
    }

    private static <T> boolean hiddenLayout(IRecipeCategory<T> category, T recipe) {
        if (!category.isHandled(recipe)) return false;
        var slots = new SlotIngredients(jei.getIngredientManager());
        try {
            category.setRecipe(slots, recipe, jei.getJeiHelpers().getFocusFactory().getEmptyFocusGroup());
        } catch (RuntimeException | LinkageError error) {
            LOGGER.warn("Could not inspect JEI recipe slots for {}", category.getRecipeType(), error);
            return false;
        }
        if (slots.ingredients(RecipeIngredientRole.INPUT).anyMatch(SurvivalView::allUnavailable)) return true;
        var outputs = slots.ingredients(RecipeIngredientRole.OUTPUT)
            .filter(choices -> choices.stream().anyMatch(Objects::nonNull)).toList();
        return !outputs.isEmpty() && outputs.stream().allMatch(SurvivalView::allUnavailable);
    }

    // Keep the slots from JEI's indexing builder, including invisible inputs, without building drawables.
    private static final class SlotIngredients extends IngredientSupplierBuilder {
        private final List<IngredientSlotBuilder> slots = new ArrayList<>();

        SlotIngredients(IIngredientManager manager) {
            super(manager);
        }

        @Override public IRecipeSlotBuilder addSlot(RecipeIngredientRole role) {
            var slot = (IngredientSlotBuilder) super.addSlot(role);
            slots.add(slot);
            return slot;
        }

        Stream<List<ITypedIngredient<?>>> ingredients(RecipeIngredientRole role) {
            return slots.stream().filter(slot -> slot.getRole() == role).map(IngredientSlotBuilder::getAllIngredients);
        }
    }
}
