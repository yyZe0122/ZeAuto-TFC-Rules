package local.mcmod.rules;

import java.util.List;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class GrainMilling {
    public static final TagKey<Item> GRAINS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("mc_mod", "millable_grains"));

    public static List<ItemStack> carryFood(ItemStack input, List<ItemStack> results) {
        if (input.is(GRAINS)) {
            for (var result : results) {
                if (FoodCapability.has(result)) FoodCapability.updateFoodFromPrevious(input, result);
            }
        }
        return results;
    }
}
