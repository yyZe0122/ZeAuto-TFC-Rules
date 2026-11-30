package local.mcmod.rules.client;

import java.util.Optional;
import java.util.UUID;
import local.mcmod.rules.PublicWaypointPackets;
import local.mcmod.rules.PublicWaypoints;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import xaero.hud.minimap.waypoint.WaypointColor;

public final class PublicWaypointScreen extends Screen {
    private static final int PANEL_W = 236;
    private static final int PANEL_H = 178;

    private final Screen parent;
    private final UUID editId;
    private final ResourceLocation dimension;
    private final int initialX, initialY, initialZ;
    private final boolean initialYIncluded;
    private final String initialName, initialInitials;

    private EditBox nameBox;
    private EditBox initialsBox;
    private EditBox xBox;
    private EditBox yBox;
    private EditBox zBox;
    private Button colorButton;
    private Button saveButton;
    private int colorIndex;

    public PublicWaypointScreen(
        Screen parent,
        UUID editId,
        ResourceLocation dimension,
        int x,
        int y,
        boolean yIncluded,
        int z,
        String name,
        String initials,
        int colorIndex
    ) {
        super(Component.translatable(editId == null
            ? "mc_mod_rules.public_waypoints.screen_add"
            : "mc_mod_rules.public_waypoints.screen_edit"));
        this.parent = parent;
        this.editId = editId;
        this.dimension = dimension;
        this.initialX = x;
        this.initialY = y;
        this.initialYIncluded = yIncluded;
        this.initialZ = z;
        this.initialName = PublicWaypoints.truncate(name, PublicWaypoints.MAX_NAME);
        this.initialInitials = PublicWaypoints.truncate(initials, PublicWaypoints.MAX_INITIALS);
        this.colorIndex = Math.floorMod(colorIndex, PublicWaypoints.COLOR_COUNT);
    }

    @Override
    protected void init() {
        int left = (width - PANEL_W) / 2 + 12;
        int top = (height - PANEL_H) / 2;
        int innerW = PANEL_W - 24;

        nameBox = addRenderableWidget(new EditBox(font, left, top + 30, innerW - 56, 18,
            Component.translatable("mc_mod_rules.public_waypoints.field_name")));
        nameBox.setMaxLength(PublicWaypoints.MAX_NAME);
        nameBox.setValue(initialName);
        nameBox.setResponder(ignored -> updateSaveState());

        initialsBox = addRenderableWidget(new EditBox(font, left + innerW - 50, top + 30, 50, 18,
            Component.translatable("mc_mod_rules.public_waypoints.field_initials")));
        initialsBox.setMaxLength(PublicWaypoints.MAX_INITIALS);
        initialsBox.setValue(initialInitials);

        int coordW = (innerW - 12) / 3;
        xBox = addRenderableWidget(new EditBox(font, left, top + 68, coordW, 18, Component.literal("X")));
        xBox.setValue(Integer.toString(initialX));
        xBox.setResponder(ignored -> updateSaveState());

        yBox = addRenderableWidget(new EditBox(font, left + coordW + 6, top + 68, coordW, 18, Component.literal("Y")));
        yBox.setValue(initialYIncluded ? Integer.toString(initialY) : "");
        yBox.setResponder(ignored -> updateSaveState());

        zBox = addRenderableWidget(new EditBox(font, left + (coordW + 6) * 2, top + 68, coordW, 18, Component.literal("Z")));
        zBox.setValue(Integer.toString(initialZ));
        zBox.setResponder(ignored -> updateSaveState());

        colorButton = addRenderableWidget(Button.builder(colorLabel(), btn -> {
            colorIndex = (colorIndex + 1) % PublicWaypoints.COLOR_COUNT;
            btn.setMessage(colorLabel());
        }).bounds(left, top + 100, innerW, 20).build());

        int btnW = (innerW - 8) / 2;
        saveButton = addRenderableWidget(Button.builder(
            Component.translatable("mc_mod_rules.public_waypoints.save"),
            btn -> submit()
        ).bounds(left, top + 144, btnW, 20).build());

        addRenderableWidget(Button.builder(
            Component.translatable("gui.cancel"),
            btn -> onClose()
        ).bounds(left + btnW + 8, top + 144, btnW, 20).build());

        setInitialFocus(nameBox);
        updateSaveState();
    }

    private Component colorLabel() {
        var color = WaypointColor.fromIndex(colorIndex);
        return Component.translatable("mc_mod_rules.public_waypoints.color", color.getName());
    }

    private void updateSaveState() {
        if (saveButton == null) return;
        boolean validName = !nameBox.getValue().trim().isEmpty();
        boolean validCoords = parseInt(xBox.getValue()) != null
            && parseInt(zBox.getValue()) != null
            && (yBox.getValue().trim().isEmpty() || parseInt(yBox.getValue()) != null);
        saveButton.active = validName && validCoords;
    }

    private static Integer parseInt(String text) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private void submit() {
        String name = nameBox.getValue().trim();
        Integer x = parseInt(xBox.getValue());
        Integer z = parseInt(zBox.getValue());
        String yText = yBox.getValue().trim();
        boolean yIncluded = !yText.isEmpty();
        Integer y = yIncluded ? parseInt(yText) : 0;
        if (name.isEmpty() || x == null || z == null || (yIncluded && y == null)) return;

        PacketDistributor.sendToServer(new PublicWaypointPackets.Upsert(
            Optional.ofNullable(editId),
            dimension,
            x, y, yIncluded, z,
            name,
            initialsBox.getValue().trim(),
            colorIndex
        ));
        onClose();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if ((keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) && saveButton != null && saveButton.active) {
            submit();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        renderBackground(graphics, mouseX, mouseY, partialTicks);
        int left = (width - PANEL_W) / 2;
        int top = (height - PANEL_H) / 2;
        graphics.fill(left, top, left + PANEL_W, top + PANEL_H, 0xCC181A1F);
        graphics.renderOutline(left, top, PANEL_W, PANEL_H, 0xFF5A6270);

        graphics.drawCenteredString(font, title, width / 2, top + 8, 0xFFFFFF);
        int innerLeft = left + 12;
        int innerW = PANEL_W - 24;
        graphics.drawString(font, Component.translatable("mc_mod_rules.public_waypoints.field_name"), innerLeft, top + 20, 0xCCCCCC);
        graphics.drawString(font, Component.translatable("mc_mod_rules.public_waypoints.field_initials"), innerLeft + innerW - 50, top + 20, 0xCCCCCC);
        graphics.drawString(font, Component.translatable("mc_mod_rules.public_waypoints.field_coords"), innerLeft, top + 58, 0xCCCCCC);

        int swatchColor = 0xFF000000 | WaypointColor.fromIndex(colorIndex).getHex();
        graphics.fill(innerLeft, top + 125, innerLeft + innerW, top + 132, swatchColor);

        super.render(graphics, mouseX, mouseY, partialTicks);
    }
}
