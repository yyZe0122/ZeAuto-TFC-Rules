package local.mcmod.rules.client;

import local.mcmod.rules.MetalFoodVesselBlock;
import local.mcmod.rules.MetalFoodVesselBlockEntity;
import local.mcmod.rules.MetalFoodVesselMenu;
import net.dries007.tfc.client.screen.BlockEntityScreen;
import net.dries007.tfc.network.ScreenButtonPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.network.PacketDistributor;

public final class MetalFoodVesselScreen extends BlockEntityScreen<MetalFoodVesselBlockEntity, MetalFoodVesselMenu> {
    private static final Component SEAL = Component.translatable("tfc.tooltip.seal_barrel");
    private static final Component UNSEAL = Component.translatable("tfc.tooltip.unseal_barrel");

    private Button sealButton;

    MetalFoodVesselScreen(MetalFoodVesselMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ResourceLocation.fromNamespaceAndPath(MetalFoodVesselBlock.MOD_ID,
            "textures/gui/" + (menu.columns() == 4 ? "wrought_iron_food_vessel" : "steel_food_vessel") + ".png"));
        imageHeight += MetalFoodVesselMenu.PLAYER_INVENTORY_OFFSET;
        inventoryLabelY += MetalFoodVesselMenu.PLAYER_INVENTORY_OFFSET;
    }

    @Override
    protected void init() {
        super.init();
        sealButton = addRenderableWidget(Button.builder(menu.isSealed() ? UNSEAL : SEAL,
            button -> PacketDistributor.sendToServer(new ScreenButtonPacket(MetalFoodVesselMenu.SEAL_BUTTON)))
            .bounds(leftPos + 48, topPos + 75, 80, 18).build());
        sealButton.active = menu.getBlockEntity() != null;
    }

    @Override
    protected void slotClicked(Slot slot, int slotId, int button, ClickType type) {
        if (menu.getBlockEntity() != null) super.slotClicked(slot, slotId, button, type);
    }

    @Override
    protected void containerTick() {
        if (menu.getBlockEntity() == null) {
            onClose();
            return;
        }
        super.containerTick();
        sealButton.setMessage(menu.isSealed() ? UNSEAL : SEAL);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        if (menu.isSealed()) drawDisabled(graphics, 0, menu.columns() * 3 - 1);
    }
}
