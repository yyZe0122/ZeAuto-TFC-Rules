package local.mcmod.rules.mixin;

import com.simibubi.create.content.fluids.transfer.GenericItemFilling;
import local.mcmod.rules.IndustrialMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = GenericItemFilling.class, remap = false)
abstract class FuelBucketFillingMixin {
    @Inject(method = "getRequiredAmountForItem(Lnet/minecraft/world/level/Level;"
        + "Lnet/minecraft/world/item/ItemStack;Lnet/neoforged/neoforge/fluids/FluidStack;)I",
        at = @At("HEAD"), cancellable = true)
    private static void mcmod$rejectOilInBucket(Level level, ItemStack stack, FluidStack availableFluid,
            CallbackInfoReturnable<Integer> cir) {
        if (stack.is(Items.BUCKET) && IndustrialMaterials.isFuelOil(availableFluid.getFluid())) {
            cir.setReturnValue(-1);
        }
    }
}
