package local.mcmod.rules.mixin;

import net.dries007.tfc.common.items.TFCItems;
import net.dries007.tfc.util.Metal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(IronGolem.class)
abstract class GolemRepairMixin {
    @ModifyArg(method = "mobInteract", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z", ordinal = 0), index = 0)
    private Item mcmod$repairWithWroughtIron(Item original) {
        return TFCItems.METAL_ITEMS.get(Metal.WROUGHT_IRON).get(Metal.ItemType.INGOT).get();
    }
}
