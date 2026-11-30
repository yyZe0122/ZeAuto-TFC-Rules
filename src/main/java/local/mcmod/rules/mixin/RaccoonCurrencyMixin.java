package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import local.mcmod.rules.CreatureResources;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "com.github.alexthe666.alexsmobs.entity.EntityRaccoon$AIStealFromVillagers", remap = false)
abstract class RaccoonCurrencyMixin {
    @ModifyExpressionValue(method = "tick", at = @At(value = "FIELD", target = "Lnet/minecraft/world/item/Items;EMERALD:Lnet/minecraft/world/item/Item;"))
    private Item mcmod$currency(Item original) { return CreatureResources.item("tfc:gem/emerald"); }
}
