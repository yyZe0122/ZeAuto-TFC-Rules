package local.mcmod.rules.client;

import java.util.List;
import local.mcmod.rules.client.HandbookPageLookup.Target;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import vazkii.patchouli.client.book.BookEntry;

public final class HandbookTargetScreen extends Screen {
    private final BookEntry entry;
    private final List<Target> targets;

    public HandbookTargetScreen(String query, BookEntry entry, List<Target> targets) {
        super(Component.translatable("mc_mod_rules.handbook.choose_target", query));
        this.entry = entry;
        this.targets = targets;
    }

    @Override
    protected void init() {
        addRenderableOnly(new StringWidget(0, 6, width, 20, title, font).alignCenter());
        addRenderableWidget(new TargetList(minecraft, width, height - 64));
        addRenderableWidget(Button.builder(CommonComponents.GUI_BACK, button -> onClose())
            .bounds((width - 120) / 2, height - 26, 120, 20).build());
    }

    @Override
    public void onClose() {
        minecraft.popGuiLayer();
    }

    private final class TargetList extends ContainerObjectSelectionList<TargetRow> {
        private TargetList(Minecraft client, int width, int listHeight) {
            super(client, width, listHeight, 32, 24);
            for (var target : targets) {
                var button = Button.builder(target.name(), pressed -> {
                    HandbookTargetScreen.this.onClose();
                    target.open(entry);
                }).tooltip(Tooltip.create(Component.literal(target.id().toString()))).build();
                addEntry(new TargetRow(button));
            }
        }

        @Override
        public int getRowWidth() {
            return Math.min(getWidth() - 28, 340);
        }
    }

    private static final class TargetRow extends ContainerObjectSelectionList.Entry<TargetRow> {
        private final Button button;

        private TargetRow(Button button) {
            this.button = button;
        }

        @Override public List<Button> children() { return List.of(button); }
        @Override public List<Button> narratables() { return children(); }

        @Override
        public void render(GuiGraphics graphics, int index, int top, int left, int width, int height,
                           int mouseX, int mouseY, boolean hovered, float partialTick) {
            button.setPosition(left, top);
            button.setWidth(width);
            button.render(graphics, mouseX, mouseY, partialTick);
        }
    }
}
