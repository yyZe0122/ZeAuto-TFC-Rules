package local.mcmod.rules.mixin;

import com.github.ysbbbbbb.kaleidoscopecookery.blockentity.kitchen.MillstoneBlockEntity;
import com.github.ysbbbbbb.kaleidoscopecookery.crafting.container.SimpleInput;
import com.github.ysbbbbbb.kaleidoscopecookery.inventory.itemhandler.MillstoneInputHandler;
import java.util.List;
import net.dries007.tfc.common.recipes.QuernRecipe;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MillstoneInputHandler.class, remap = false)
abstract class CookeryMillstoneInputMixin {
    @Shadow @Final private MillstoneBlockEntity millstone;

    @Inject(method = "insertItem(ILnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/item/ItemStack;",
        at = @At("HEAD"), cancellable = true)
    private void mcmod$simulateQuernInput(int slot, ItemStack stack, boolean simulate, CallbackInfoReturnable<ItemStack> cir) {
        if (!simulate || stack.isEmpty()) return;

        Level level = millstone.getLevel();
        if (level == null || !millstone.isOutputEmpty() || !millstone.getInput().isEmpty()) {
            cir.setReturnValue(stack);
            return;
        }

        // Cookery matches its own recipes before its Create conversion. KTFCC's quern fallback runs last.
        ItemStack sample = stack.copy();
        SimpleInput input = new SimpleInput(List.of(sample));
        if (millstone.matchRecipe(input, level).isEmpty() && QuernRecipe.getRecipe(sample) == null) {
            cir.setReturnValue(stack);
            return;
        }

        int remaining = stack.getCount() - MillstoneBlockEntity.MAX_INPUT_COUNT;
        cir.setReturnValue(remaining > 0 ? stack.copyWithCount(remaining) : ItemStack.EMPTY);
    }
}
