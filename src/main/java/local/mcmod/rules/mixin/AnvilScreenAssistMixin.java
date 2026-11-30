package local.mcmod.rules.mixin;

import local.mcmod.rules.client.AnvilForgeAssist;
import net.dries007.tfc.client.screen.AnvilScreen;
import net.dries007.tfc.client.screen.BlockEntityScreen;
import net.dries007.tfc.common.blockentities.AnvilBlockEntity;
import net.dries007.tfc.common.container.AnvilContainer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = AnvilScreen.class, remap = false)
abstract class AnvilScreenAssistMixin extends BlockEntityScreen<AnvilBlockEntity, AnvilContainer> {
    AnvilScreenAssistMixin(AnvilContainer container, Inventory inv, Component name, ResourceLocation texture) {
        super(container, inv, name, texture);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void mcmod$addAssistButtons(CallbackInfo ci) {
        addRenderableWidget(AnvilForgeAssist.createAutoButton(getGuiLeft(), getGuiTop()));
        addRenderableWidget(AnvilForgeAssist.createHintButton(getGuiLeft(), getGuiTop()));
    }

    @Inject(method = "renderBg", at = @At("TAIL"))
    private void mcmod$renderStepHint(GuiGraphics graphics, float partialTicks, int mouseX, int mouseY, CallbackInfo ci) {
        AnvilForgeAssist.renderHint(graphics, blockEntity, getGuiLeft(), getGuiTop());
    }
}
