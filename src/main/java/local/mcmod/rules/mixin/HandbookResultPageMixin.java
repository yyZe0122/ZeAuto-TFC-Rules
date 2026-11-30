package local.mcmod.rules.mixin;

import local.mcmod.rules.client.HandbookPageLookup;
import local.mcmod.rules.client.HandbookTargetScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vazkii.patchouli.client.book.gui.GuiBookEntryList;
import vazkii.patchouli.client.book.gui.button.GuiButtonEntry;

@Mixin(value = GuiBookEntryList.class, remap = false)
abstract class HandbookResultPageMixin {
    @Shadow public abstract String getSearchQuery();

    @Inject(method = "createSearchBar", at = @At("RETURN"))
    private void mcmod$allowFullResourceId(CallbackInfoReturnable<EditBox> callback) {
        var screen = (GuiBookEntryList) (Object) this;
        if (screen.book.id.equals(HandbookPageLookup.FIELD_GUIDE)) callback.getReturnValue().setMaxLength(256);
    }

    @Inject(method = "handleButtonEntry", at = @At("HEAD"), cancellable = true)
    private void mcmod$openSearchPage(Button button, CallbackInfo ci) {
        if (Screen.hasShiftDown()) return;
        String query = getSearchQuery().strip();
        if (query.isEmpty()) return;
        var entry = ((GuiButtonEntry) button).getEntry();
        var targets = ((HandbookPageLookup) (Object) entry).mcmod$exactTargets(query);
        if (targets.isEmpty()) return;
        if (targets.size() == 1) {
            targets.getFirst().open(entry);
        } else {
            Minecraft.getInstance().pushGuiLayer(new HandbookTargetScreen(query, entry, targets));
        }
        ci.cancel();
    }
}
