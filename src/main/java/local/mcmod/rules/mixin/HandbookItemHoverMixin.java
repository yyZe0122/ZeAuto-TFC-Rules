package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.function.Supplier;
import local.mcmod.rules.client.HandbookItems;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import vazkii.patchouli.client.book.text.Word;

@Mixin(value = Word.class, remap = false)
public abstract class HandbookItemHoverMixin {
    @Shadow @Final private Supplier<Boolean> onClick;

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/GuiGraphics;renderComponentHoverEffect(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Style;II)V"))
    private void showHandbookItem(GuiGraphics graphics, Font font, Style style, int x, int y,
                                  Operation<Void> original) {
        if (onClick instanceof HandbookItems.Link item) {
            item.hover();
        } else {
            original.call(graphics, font, style, x, y);
        }
    }
}
