package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.dries007.tfc.common.items.TFCItems;
import net.dries007.tfc.util.Metal;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.crafting.CompoundIngredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = {"net.mcreator.borninchaosv.item.TridentHayforkItem$1", "net.mcreator.borninchaosv.item.WoodSplitterAxeItem$1"}, remap = false)
abstract class BornFarmToolRepairMixin {
    @ModifyReturnValue(method = "getRepairIngredient", at = @At("RETURN"))
    private Ingredient mcmod$repairIron(Ingredient original) {
        return CompoundIngredient.of(original, Ingredient.of(Tags.Items.INGOTS_IRON),
            Ingredient.of(TFCItems.METAL_ITEMS.get(Metal.WROUGHT_IRON).get(Metal.ItemType.INGOT).get()));
    }
}
