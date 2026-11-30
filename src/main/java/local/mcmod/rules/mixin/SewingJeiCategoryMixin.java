package local.mcmod.rules.mixin;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.container.SewingTableContainer;
import net.dries007.tfc.common.recipes.SewingRecipe;
import net.dries007.tfc.compat.jei.category.SewingRecipeCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.Tags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SewingRecipeCategory.class, remap = false)
abstract class SewingJeiCategoryMixin {
    @Inject(method = "setRecipe(Lmezz/jei/api/gui/builder/IRecipeLayoutBuilder;Lnet/dries007/tfc/common/recipes/SewingRecipe;Lmezz/jei/api/recipe/IFocusGroup;)V",
            at = @At("TAIL"))
    private void mcmod$indexSewingInputs(IRecipeLayoutBuilder builder, SewingRecipe recipe, IFocusGroup focuses, CallbackInfo ci) {
        boolean darkCloth = false;
        boolean lightCloth = false;
        for (int i = 0; i < SewingTableContainer.MAX_SQUARES; i++) {
            int square = recipe.getSquare(i);
            darkCloth |= square == SewingTableContainer.BURLAP_ID;
            lightCloth |= square == SewingTableContainer.WOOL_ID;
        }
        if (darkCloth) builder.addInvisibleIngredients(RecipeIngredientRole.INPUT)
            .addIngredients(Ingredient.of(TFCTags.Items.SEWING_DARK_CLOTH));
        if (lightCloth) builder.addInvisibleIngredients(RecipeIngredientRole.INPUT)
            .addIngredients(Ingredient.of(TFCTags.Items.SEWING_LIGHT_CLOTH));
        for (int i = 0; i < SewingTableContainer.MAX_STITCHES; i++) {
            if (recipe.getStitch(i)) {
                builder.addInvisibleIngredients(RecipeIngredientRole.INPUT).addIngredients(Ingredient.of(Tags.Items.STRINGS));
                break;
            }
        }
        builder.addInvisibleIngredients(RecipeIngredientRole.INPUT)
            .addIngredients(Ingredient.of(TFCTags.Items.SEWING_NEEDLES));
    }
}
