package local.mcmod.rules.mixin;

import com.github.alexthe666.alexsmobs.entity.EntitySharkToothArrow;
import com.github.alexthe666.alexsmobs.item.AMItemRegistry;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = EntitySharkToothArrow.class, remap = false)
abstract class SharkToothArrowPickupMixin {
    @Inject(method = "getPickupItem()Lnet/minecraft/world/item/ItemStack;", at = @At("HEAD"), cancellable = true, require = 1)
    private void mcmod$recoverFiredAmmo(CallbackInfoReturnable<ItemStack> cir) {
        var ammo = ((EntitySharkToothArrow) (Object) this).getPickupItemStackOrigin();
        if (ammo.is(AMItemRegistry.SHARK_TOOTH_ARROW.get())) cir.setReturnValue(ammo.copy());
    }
}
