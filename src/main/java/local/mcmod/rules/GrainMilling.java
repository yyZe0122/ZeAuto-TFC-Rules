package local.mcmod.rules;

import java.util.List;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.minecraft.world.item.ItemStack;

public final class GrainMilling {
    public static ItemStack snapshot(ItemStack input) {
        return FoodCapability.has(input) ? input.copyWithCount(1) : ItemStack.EMPTY;
    }

    public static List<ItemStack> carryFood(ItemStack input, List<ItemStack> results) {
        for (ItemStack result : results) carryFood(input, result);
        return results;
    }

    public static ItemStack carryFood(ItemStack input, ItemStack result) {
        if (FoodCapability.has(input) && FoodCapability.has(result)) {
            FoodCapability.updateFoodFromPrevious(input, result);
        }
        return result;
    }
}
