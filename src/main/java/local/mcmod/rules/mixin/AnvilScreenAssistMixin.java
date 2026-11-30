package local.mcmod.rules.mixin;

import local.mcmod.rules.client.AnvilForgeAssist;
import net.dries007.tfc.client.screen.AnvilScreen;
import net.dries007.tfc.client.screen.BlockEntityScreen;
import net.dries007.tfc.common.blockentities.AnvilBlockEntity;
import net.dries007.tfc.common.container.AnvilContainer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = AnvilScreen.class, remap = false)
abstract class AnvilScreenAssistMixin extends BlockEntityScreen<AnvilBlockEntity, AnvilContainer> {
    @Unique private Button mcmod$forgeButton;
    @Unique private Button mcmod$hintButton;

    AnvilScreenAssistMixin(AnvilContainer container, Inventory inv, Component name, ResourceLocation texture) {
        super(container, inv, name, texture);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void mcmod$addAssistButtons(CallbackInfo ci) {
        mcmod$forgeButton = addRenderableWidget(AnvilForgeAssist.createForgeButton((AnvilScreen) (Object) this, getGuiLeft(), getGuiTop()));
        mcmod$hintButton = addRenderableWidget(AnvilForgeAssist.createHintButton(getGuiLeft(), getGuiTop()));
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int button) {
        return !mcmod$contains(mcmod$forgeButton, mouseX, mouseY) && !mcmod$contains(mcmod$hintButton, mouseX, mouseY)
            && super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, button);
    }

    @Unique
    private static boolean mcmod$contains(Button button, double x, double y) {
        // Disabled widgets must still be inside for both container mouse handlers.
        return x >= button.getX() && x < button.getX() + button.getWidth()
            && y >= button.getY() && y < button.getY() + button.getHeight();
    }

    @Override
    public void removed() {
        AnvilForgeAssist.close((AnvilScreen) (Object) this);
        super.removed();
    }

    @Inject(method = "renderBg", at = @At("TAIL"))
    private void mcmod$renderStepHint(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY, CallbackInfo ci) {
        AnvilForgeAssist.renderHint(graphics, blockEntity, getGuiLeft(), getGuiTop());
    }
}
