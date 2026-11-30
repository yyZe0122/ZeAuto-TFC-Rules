package local.mcmod.rules.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import local.mcmod.rules.AnvilJob;
import local.mcmod.rules.AnvilStepPacket;
import net.dries007.tfc.client.screen.AnvilScreen;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.blockentities.AnvilBlockEntity;
import net.dries007.tfc.common.component.forge.ForgeStep;
import net.dries007.tfc.common.component.forge.Forging;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.dries007.tfc.common.recipes.AnvilRecipe;
import net.dries007.tfc.config.TFCConfig;
import net.dries007.tfc.util.Helpers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "mc_mod_rules", value = Dist.CLIENT)
public final class AnvilForgeAssist {
    private static final int STEP_INTERVAL_TICKS = 2;
    private static final int ACK_TIMEOUT_TICKS = 15;
    private static final Path CONFIG = FMLPaths.CONFIGDIR.get().resolve("mc_mod_rules/forging.properties");

    private static boolean loaded;
    private static boolean autoForge;
    private static boolean showHint = true;

    private static long tickCounter;
    private static long lastSentTick;
    private static AnvilStepPacket inFlight;

    private AnvilForgeAssist() {}

    private static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        if (!Files.isRegularFile(CONFIG)) return;
        var props = new Properties();
        try (var reader = Files.newBufferedReader(CONFIG)) {
            props.load(reader);
            autoForge = Boolean.parseBoolean(props.getProperty("autoForge", "false"));
            showHint = Boolean.parseBoolean(props.getProperty("showHint", "true"));
        } catch (IOException ignored) {
        }
    }

    private static void save() {
        var props = new Properties();
        props.setProperty("autoForge", Boolean.toString(autoForge));
        props.setProperty("showHint", Boolean.toString(showHint));
        try {
            Files.createDirectories(CONFIG.getParent());
            try (var writer = Files.newBufferedWriter(CONFIG)) {
                props.store(writer, "MC Mod Rules anvil forging assist preferences");
            }
        } catch (IOException ignored) {
        }
    }

    public static Button createAutoButton(int guiLeft, int guiTop) {
        ensureLoaded();
        var btn = Button.builder(autoLabel(), button -> {
            autoForge = !autoForge;
            inFlight = null;
            save();
            button.setMessage(autoLabel());
            button.setTooltip(Tooltip.create(autoTooltip()));
        }).bounds(guiLeft + 80, guiTop - 18, 46, 16).build();
        btn.setTooltip(Tooltip.create(autoTooltip()));
        return btn;
    }

    public static Button createHintButton(int guiLeft, int guiTop) {
        ensureLoaded();
        var btn = Button.builder(hintLabel(), button -> {
            showHint = !showHint;
            save();
            button.setMessage(hintLabel());
            button.setTooltip(Tooltip.create(hintTooltip()));
        }).bounds(guiLeft + 128, guiTop - 18, 46, 16).build();
        btn.setTooltip(Tooltip.create(hintTooltip()));
        return btn;
    }

    private static Component autoLabel() {
        return Component.translatable(autoForge ? "mc_mod_rules.forging.auto_on" : "mc_mod_rules.forging.auto_off");
    }

    private static Component autoTooltip() {
        return Component.translatable(autoForge ? "mc_mod_rules.forging.auto_on.tooltip" : "mc_mod_rules.forging.auto_off.tooltip");
    }

    private static Component hintLabel() {
        return Component.translatable(showHint ? "mc_mod_rules.forging.hint_on" : "mc_mod_rules.forging.hint_off");
    }

    private static Component hintTooltip() {
        return Component.translatable(showHint ? "mc_mod_rules.forging.hint_on.tooltip" : "mc_mod_rules.forging.hint_off.tooltip");
    }

    public static void renderHint(GuiGraphics graphics, AnvilBlockEntity anvil, int guiLeft, int guiTop) {
        ensureLoaded();
        if (!showHint) return;
        var next = computeNext(anvil);
        if (next == null) return;
        int x = guiLeft + next.buttonX();
        int y = guiTop + next.buttonY();
        int border = autoForge ? 0xFF3CE6A0 : 0xFFFFD84D;
        graphics.fill(x - 1, y - 1, x + 17, y, border);
        graphics.fill(x - 1, y + 16, x + 17, y + 17, border);
        graphics.fill(x - 1, y, x, y + 16, border);
        graphics.fill(x + 16, y, x + 17, y + 16, border);
    }

    private static ForgeStep computeNext(AnvilBlockEntity anvil) {
        var stack = anvil.getInventory().getStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN);
        if (stack.isEmpty()) return null;
        var forging = anvil.getMainInputForging();
        var recipe = forging.getRecipe();
        if (recipe == null || !recipe.isCorrectTier(anvil.getTier())) return null;
        return solve(forging, recipe);
    }

    private static ForgeStep solve(Forging forging, AnvilRecipe recipe) {
        return AnvilSolver.solveNextStep(forging.work(), forging.isWorked(), forging.lastSteps(), forging.target(),
            recipe.getRules(), TFCConfig.SERVER.anvilAcceptableWorkRange.get());
    }

    private static boolean hasHammer(AnvilBlockEntity anvil, Player player) {
        return Helpers.isItem(anvil.getInventory().getStackInSlot(AnvilBlockEntity.SLOT_HAMMER), TFCTags.Items.TOOLS_HAMMER)
            || Helpers.isItem(player.getMainHandItem(), TFCTags.Items.TOOLS_HAMMER)
            || Helpers.isItem(player.getOffhandItem(), TFCTags.Items.TOOLS_HAMMER);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        tickCounter++;
        var mc = Minecraft.getInstance();
        if (!(mc.screen instanceof AnvilScreen screen) || mc.player == null) {
            inFlight = null;
            return;
        }
        ensureLoaded();
        if (!autoForge) {
            inFlight = null;
            return;
        }
        var menu = screen.getMenu();
        var anvil = menu.getBlockEntity();
        long version = ((AnvilJob) anvil).mcmod$workpieceVersion();
        var stack = anvil.getInventory().getStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN);
        if (version == 0 || stack.isEmpty()) {
            inFlight = null;
            return;
        }
        var forging = anvil.getMainInputForging();
        var recipe = forging.getRecipe();
        if (recipe == null || !recipe.isCorrectTier(anvil.getTier())) {
            inFlight = null;
            return;
        }
        var heat = HeatCapability.get(stack);
        if (heat != null && !heat.canWork()) {
            inFlight = null;
            return;
        }
        if (!hasHammer(anvil, mc.player)) {
            inFlight = null;
            return;
        }

        long sinceSend = tickCounter - lastSentTick;
        if (sinceSend < STEP_INTERVAL_TICKS) return;
        var itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        var recipeId = AnvilRecipe.getId(recipe);
        int work = forging.work();
        int total = forging.totalWorked();
        if (inFlight != null && sinceSend < ACK_TIMEOUT_TICKS
                && inFlight.containerId() == menu.containerId && inFlight.workpieceVersion() == version
                && inFlight.expectedWork() == work && inFlight.expectedTotalWorked() == total
                && inFlight.expectedItemId().equals(itemId) && inFlight.expectedRecipeId().equals(recipeId)) return;

        var next = solve(forging, recipe);
        if (next == null) {
            inFlight = null;
            return;
        }

        inFlight = new AnvilStepPacket(menu.containerId, next.ordinal(), itemId, work, total, recipeId, version);
        PacketDistributor.sendToServer(inFlight);
        lastSentTick = tickCounter;
    }
}
