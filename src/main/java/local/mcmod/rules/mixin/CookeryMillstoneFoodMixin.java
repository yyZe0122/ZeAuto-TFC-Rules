package local.mcmod.rules.mixin;

import com.github.ysbbbbbb.kaleidoscopecookery.blockentity.kitchen.MillstoneBlockEntity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import local.mcmod.rules.GrainMilling;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = MillstoneBlockEntity.class, remap = false)
abstract class CookeryMillstoneFoodMixin {
    @Shadow private ItemStack input;

    // This copy is inserted before the input is cleared. KTFCC's quern assembly uses its own branch.
    @ModifyExpressionValue(method = "lambda$tick$2(Lnet/minecraft/world/item/ItemStack;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;copy()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack mcmod$ageMilledFood(ItemStack result) {
        return GrainMilling.carryFood(GrainMilling.snapshot(input), result);
    }
}
