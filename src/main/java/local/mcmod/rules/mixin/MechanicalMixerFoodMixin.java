package local.mcmod.rules.mixin;

import com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlockEntity;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MechanicalMixerBlockEntity.class, remap = false)
abstract class MechanicalMixerFoodMixin {
    @Unique private static final Set<ResourceLocation> mcmod$needsAssembly = Set.of(
        ResourceLocation.parse("ktfcc:cooked_rice"),
        ResourceLocation.parse("kaleidoscope_cookery:raw_meatball"),
        ResourceLocation.parse("born_in_chaos_v1:creepy_cookies_with_milk_craft"));

    @Inject(method = "matchStaticFilters(Lnet/minecraft/world/item/crafting/RecipeHolder;)Z",
        at = @At("HEAD"), cancellable = true, require = 1, allow = 1)
    private void mcmod$keepCraftingAssembly(RecipeHolder<? extends Recipe<?>> recipe, CallbackInfoReturnable<Boolean> cir) {
        if (mcmod$needsAssembly.contains(recipe.id())) cir.setReturnValue(false);
    }
}
