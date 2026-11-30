package local.mcmod.rules.mixin;

import local.mcmod.rules.AnvilJob;
import net.dries007.tfc.common.blockentities.AnvilBlockEntity;
import net.dries007.tfc.common.blockentities.TFCBlockEntity;
import net.dries007.tfc.common.recipes.AnvilRecipe;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = TFCBlockEntity.class, remap = false)
abstract class AnvilWorkpieceSyncMixin {
    @Unique private static final String mcmod$VERSION_TAG = "mc_mod_rules:workpiece_version";
    @Unique private static final String mcmod$SMITH_TAG = "mc_mod_rules:anvil_smith";
    @Unique private static final String mcmod$RECIPE_TAG = "mc_mod_rules:anvil_recipe";
    @Unique private static final String mcmod$TARGET_TAG = "mc_mod_rules:anvil_target";

    @Inject(method = "getUpdateTag", at = @At("RETURN"))
    private void mcmod$writeWorkpieceVersion(HolderLookup.Provider registries, CallbackInfoReturnable<CompoundTag> cir) {
        if (this instanceof AnvilJob job) {
            var tag = cir.getReturnValue();
            tag.putLong(mcmod$VERSION_TAG, job.mcmod$workpieceVersion());
            var smith = job.mcmod$smith();
            if (smith != null) tag.putUUID(mcmod$SMITH_TAG, smith);
            // The inventory's save codec omits the plan. Keep the live plan paired with its version.
            var forging = ((AnvilBlockEntity) (Object) this).getMainInputForging();
            var recipe = forging.getRecipe();
            var recipeId = recipe == null ? null : AnvilRecipe.getId(recipe);
            if (recipeId != null) {
                tag.putString(mcmod$RECIPE_TAG, recipeId.toString());
                tag.putInt(mcmod$TARGET_TAG, forging.target());
            }
        }
    }

    @Inject(method = "handleUpdateTag", at = @At("TAIL"))
    private void mcmod$readWorkpieceVersion(CompoundTag tag, HolderLookup.Provider registries, CallbackInfo ci) {
        mcmod$applyWorkpiece(tag);
    }

    @Inject(method = "onDataPacket", at = @At("TAIL"))
    private void mcmod$updateWorkpieceVersion(Connection connection, ClientboundBlockEntityDataPacket packet,
            HolderLookup.Provider registries, CallbackInfo ci) {
        var tag = packet.getTag();
        if (tag != null) mcmod$applyWorkpiece(tag);
    }

    @Unique
    private void mcmod$applyWorkpiece(CompoundTag tag) {
        if (this instanceof AnvilJob job) {
            job.mcmod$syncWorkpiece(tag.getLong(mcmod$VERSION_TAG),
                tag.hasUUID(mcmod$SMITH_TAG) ? tag.getUUID(mcmod$SMITH_TAG) : null);
            var anvil = (AnvilBlockEntity) (Object) this;
            if (!tag.contains(mcmod$RECIPE_TAG) || anvil.getInventory().getStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN).isEmpty()) return;
            var recipeId = ResourceLocation.tryParse(tag.getString(mcmod$RECIPE_TAG));
            var recipe = recipeId == null ? null : AnvilRecipe.byId(recipeId);
            if (recipe != null) {
                anvil.getMainInputForging().setRecipe(new RecipeHolder<>(recipeId, recipe), tag.getInt(mcmod$TARGET_TAG));
            }
        }
    }
}
