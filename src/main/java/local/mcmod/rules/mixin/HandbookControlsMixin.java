package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import local.mcmod.rules.client.HandbookItems;
import local.mcmod.rules.client.HandbookPageLookup;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vazkii.patchouli.client.book.gui.GuiBook;
import vazkii.patchouli.common.book.Book;

@Mixin(value = GuiBook.class, remap = false)
abstract class HandbookControlsMixin {
    @Shadow @Final public Book book;
    @Shadow abstract void changePage(boolean left, boolean sound);

    // Patchouli caches its JEI keys before JEI finishes registering them on this client.
    @WrapOperation(method = "keyPressed(III)Z", at = @At(value = "INVOKE",
            target = "Lvazkii/patchouli/client/jei/PatchouliJeiPlugin;handleRecipeKeybind(IILnet/minecraft/world/item/ItemStack;)Z"))
    private boolean mcmod$useCurrentJeiKeys(int keyCode, int scanCode, ItemStack stack, Operation<Boolean> original) {
        if (book.id.equals(HandbookPageLookup.FIELD_GUIDE)) {
            return HandbookItems.handleRecipeKey(keyCode, scanCode, stack);
        }
        return original.call(keyCode, scanCode, stack);
    }

    @Inject(method = "mouseScrolled(DDDD)Z", at = @At("HEAD"), cancellable = true)
    private void mcmod$turnPage(double x, double y, double horizontal, double vertical,
                                CallbackInfoReturnable<Boolean> result) {
        if (vertical != 0) {
            changePage(vertical > 0, true);
            result.setReturnValue(true);
        }
    }
}
