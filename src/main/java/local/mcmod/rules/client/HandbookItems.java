package local.mcmod.rules.client;

import java.util.ArrayList;
import java.util.function.Supplier;
import com.mojang.blaze3d.platform.InputConstants;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.registration.IIngredientAliasRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import vazkii.patchouli.client.book.gui.GuiBook;
import vazkii.patchouli.client.book.text.BookTextParser;
import vazkii.patchouli.client.book.text.SpanState;

@JeiPlugin
@EventBusSubscriber(modid = "mc_mod_rules", value = Dist.CLIENT)
public final class HandbookItems implements IModPlugin {
    private static IJeiRuntime jei;

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> BookTextParser.register(HandbookItems::itemName, "packitem"));
    }

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath("mc_mod_rules", "handbook");
    }

    @Override public void registerIngredientAliases(IIngredientAliasRegistration registration) { WorkshopHints.registerAliases(registration); }
    @Override public void registerRecipes(IRecipeRegistration registration) { WorkshopHints.registerInfo(registration); }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        jei = runtime;
        SurvivalView.bind(runtime);
    }

    @Override
    public void onRuntimeUnavailable() {
        jei = null;
        SurvivalView.bind(null);
    }

    public static boolean handleRecipeKey(int keyCode, int scanCode, ItemStack stack) {
        if (jei == null || SurvivalView.unavailable(stack)) return false;
        var key = InputConstants.getKey(keyCode, scanCode);
        var bindings = jei.getKeyMappings();
        if (bindings.getShowRecipe().isActiveAndMatches(key)) {
            showRecipes(stack, RecipeIngredientRole.OUTPUT);
        } else if (bindings.getShowUses().isActiveAndMatches(key)) {
            showRecipes(stack, RecipeIngredientRole.INPUT);
        } else {
            return false;
        }
        return true;
    }

    private static void showRecipes(ItemStack stack, RecipeIngredientRole role) {
        var focus = jei.getJeiHelpers().getFocusFactory().createFocus(role, VanillaTypes.ITEM_STACK, stack);
        jei.getRecipesGui().show(focus);
    }

    private static String itemName(String id, SpanState state) {
        var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow();
        var stack = item.getDefaultInstance();
        state.cluster = new ArrayList<>();
        state.pushStyle(Style.EMPTY.withColor(state.book.linkColor));
        state.onClick = new Link(state.gui, stack, state.onClick);
        return ChatFormatting.stripFormatting(stack.getHoverName().getString());
    }

    public static final class Link implements Supplier<Boolean> {
        private final GuiBook book;
        private final ItemStack stack;
        private final Supplier<Boolean> entryLink;

        private Link(GuiBook book, ItemStack stack, Supplier<Boolean> entryLink) {
            this.book = book;
            this.stack = stack;
            this.entryLink = entryLink;
        }

        public void hover() {
            book.setTooltipStack(stack);
        }

        @Override
        public Boolean get() {
            // Leave Shift-click to Patchouli's native item-to-entry mapping.
            if (Screen.hasShiftDown()) return false;
            if (entryLink != null) return entryLink.get();
            if (jei == null || SurvivalView.unavailable(stack)) return false;
            showRecipes(stack, RecipeIngredientRole.OUTPUT);
            return true;
        }
    }
}
