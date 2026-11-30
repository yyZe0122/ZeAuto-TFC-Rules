package local.mcmod.rules.client;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.caffeinemc.mods.sodium.client.SodiumClientMod;
import net.caffeinemc.mods.sodium.client.config.ConfigManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ScreenEvent;
import static local.mcmod.rules.client.GraphicsPresets.label;

@EventBusSubscriber(modid = "mc_mod_rules", value = Dist.CLIENT)
public final class GraphicsPresetScreen extends Screen {
    private static final Path SEEN = FMLPaths.CONFIGDIR.get().resolve("mc_mod_rules-graphics.seen");
    private static boolean handled = Files.exists(SEEN);
    private final Screen parent;
    private final boolean firstRun;
    private Component current;

    GraphicsPresetScreen(Screen parent, boolean firstRun) {
        super(label("title"));
        this.parent = parent;
        this.firstRun = firstRun;
    }

    @SubscribeEvent
    public static void firstTitle(ScreenEvent.Opening event) {
        if (!handled && event.getNewScreen() instanceof TitleScreen title && !SodiumClientMod.options().isReadOnly()) {
            ConfigManager.CONFIG.resetAllOptionsFromBindings();
            event.setNewScreen(new GraphicsPresetScreen(title, true));
        }
    }

    @Override
    protected void init() {
        int buttonWidth = Math.min(240, width - 20);
        int x = (width - buttonWidth) / 2, y = height / 2 - 36;
        current = label("custom");
        for (var preset : GraphicsPresets.Preset.values()) {
            if (preset.matches()) current = label(preset.key);
            addRenderableWidget(Button.builder(label("choice", label(preset.key), preset.view, preset.simulation), button -> {
                preset.select();
                if (firstRun) ConfigManager.CONFIG.applyAllOptions();
                onClose();
            }).bounds(x, y, buttonWidth, 20).tooltip(Tooltip.create(label(preset.key + ".hint"))).build());
            y += 24;
        }
        addRenderableWidget(Button.builder(firstRun ? label("keep") : CommonComponents.GUI_BACK, button -> onClose())
            .bounds(x, y + 4, buttonWidth, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int center = width / 2, top = height / 2 - 81;
        graphics.drawCenteredString(font, title, center, top, 0xffffff);
        graphics.drawCenteredString(font, label("current", current), center, top + 15, 0xd8d8d8);
        graphics.drawCenteredString(font, label(firstRun ? "first_hint" : "edit_hint"), center, top + 29, 0xb0b0b0);
    }

    @Override
    public void onClose() {
        if (firstRun) {
            handled = true;
            try {
                Files.writeString(SEEN, "1\n");
            } catch (IOException error) {
                LogUtils.getLogger().warn("Could not save the graphics preset prompt preference", error);
            }
        }
        minecraft.setScreen(parent);
    }
}
