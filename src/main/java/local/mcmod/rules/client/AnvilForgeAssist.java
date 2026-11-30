package local.mcmod.rules.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.UUID;
import local.mcmod.rules.AnvilJob;
import local.mcmod.rules.AnvilRules;
import local.mcmod.rules.AnvilStepPacket;
import local.mcmod.rules.AnvilStepPacket.BloomContinuation;
import local.mcmod.rules.AnvilStepPacket.StrikeReceipt;
import local.mcmod.rules.AnvilStepPacket.StrikeResult;
import net.dries007.tfc.client.screen.AnvilScreen;
import net.dries007.tfc.client.screen.button.AnvilStepButton;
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
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RecipesUpdatedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "mc_mod_rules", value = Dist.CLIENT)
public final class AnvilForgeAssist {
    private static final int STEP_INTERVAL_TICKS = 2;
    private static final int ACK_TIMEOUT_TICKS = 15;
    private static final int UNLOCK_TIMEOUT_TICKS = 40;
    private static final int BLOOM_SYNC_TICKS = 3;
    private static final Path CONFIG = FMLPaths.CONFIGDIR.get().resolve("mc_mod_rules/forging.properties");
    private static final String TEXT = "mc_mod_rules.forging.";

    private static boolean loaded;
    private static boolean showHint = true;

    private static AnvilScreen screen;
    private static Button forgeButton;
    private static PlanState cachedPlan;
    private static ButtonState cachedButton;
    private static ForgeTask task;
    private static long tickCounter;
    private static long lastSentTick;
    private static AnvilStepPacket inFlight;
    private static StrikeReceipt receipt;
    private static long bloomSyncDeadline;

    private record ForgeTask(int containerId, BlockPos anvilPos, long workpieceVersion,
            ResourceLocation itemId, ResourceLocation recipeId, boolean allowBloomChain) {
        private boolean matches(Workpiece piece) {
            return workpieceVersion == piece.version() && itemId.equals(piece.itemId()) && recipeId.equals(piece.recipeId());
        }
    }

    private record Workpiece(ItemStack stack, Forging forging, AnvilRecipe recipe, ResourceLocation recipeId,
            long version, UUID smith) {
        private ResourceLocation itemId() {
            return AnvilRules.itemId(stack);
        }
    }

    private record PlanKey(long version, ResourceLocation itemId, int tier, AnvilRecipe recipe, boolean inputMatches) {}
    private record PlanState(PlanKey key, String reason, ItemStack result, boolean automatic) {}
    private record ButtonState(ItemStack result, String tooltipKey, boolean running, boolean locked, boolean bloomChain) {}

    private AnvilForgeAssist() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> AnvilStepPacket.registerClientReceiptHandler(AnvilForgeAssist::receiveStrikeReceipt));
    }

    @SubscribeEvent
    public static void recipesUpdated(RecipesUpdatedEvent event) {
        cachedPlan = null;
    }

    private static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        if (!Files.isRegularFile(CONFIG)) return;
        var props = new Properties();
        try (var reader = Files.newBufferedReader(CONFIG)) {
            props.load(reader);
            showHint = Boolean.parseBoolean(props.getProperty("showHint", "true"));
        } catch (IOException ignored) {
        }
    }

    private static void save() {
        var props = new Properties();
        props.setProperty("showHint", Boolean.toString(showHint));
        try {
            Files.createDirectories(CONFIG.getParent());
            try (var writer = Files.newBufferedWriter(CONFIG)) {
                props.store(writer, "MC Mod Rules anvil forging assist preferences");
            }
        } catch (IOException ignored) {
        }
    }

    public static Button createForgeButton(AnvilScreen owner, int guiLeft, int guiTop) {
        if (screen != owner) {
            stop();
            clearStrike();
            cachedPlan = null;
        }
        screen = owner;
        cachedButton = null;
        forgeButton = Button.builder(Component.translatable(TEXT + "start"), button -> onForgePressed(owner))
            .bounds(guiLeft + 80, guiTop - 18, 46, 16).build();
        var anvil = owner.getMenu().getBlockEntity();
        var piece = readWorkpiece(anvil);
        var plan = planState(anvil, piece);
        refreshButton(piece, plan, blockedReason(anvil, Minecraft.getInstance().player, piece, plan));
        return forgeButton;
    }

    private static void onForgePressed(AnvilScreen owner) {
        var mc = Minecraft.getInstance();
        if (screen != owner || mc.screen != owner || mc.player == null) return;
        var menu = owner.getMenu();
        var anvil = menu.getBlockEntity();
        var piece = readWorkpiece(anvil);
        var plan = planState(anvil, piece);
        String reason = blockedReason(anvil, mc.player, piece, plan);
        if (task != null) {
            stop();
        } else if (inFlight == null && reason == null && mc.isWindowActive()
                && mc.player.containerMenu == menu && menu.stillValid(mc.player)) {
            task = new ForgeTask(menu.containerId, anvil.getBlockPos(), piece.version(), piece.itemId(), piece.recipeId(),
                AnvilRules.startsBloomChain(piece.itemId(), plan.result()));
        }
        refreshButton(piece, plan, reason);
    }

    public static void close(AnvilScreen owner) {
        if (screen != owner) return;
        stop();
        clearStrike();
        screen = null;
        forgeButton = null;
        cachedPlan = null;
        cachedButton = null;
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

    private static Workpiece readWorkpiece(AnvilBlockEntity anvil) {
        var stack = anvil.getInventory().getStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN);
        var forging = anvil.getMainInputForging();
        var recipe = forging.getRecipe();
        var recipeId = recipe == null ? null : AnvilRecipe.getId(recipe);
        var job = (AnvilJob) anvil;
        return new Workpiece(stack, forging, recipe, recipeId, job.mcmod$workpieceVersion(), job.mcmod$smith());
    }

    private static PlanState planState(AnvilBlockEntity anvil, Workpiece piece) {
        var recipe = piece.recipe();
        boolean inputMatches = piece.recipeId() != null && recipe.getInput().test(piece.stack());
        int tier = anvil.getTier();
        var key = new PlanKey(piece.version(), piece.itemId(), tier, recipe, inputMatches);
        if (cachedPlan != null && key.equals(cachedPlan.key())) return cachedPlan;

        if (piece.stack().isEmpty()) {
            cachedPlan = new PlanState(key, "empty", ItemStack.EMPTY, false);
        } else if (!inputMatches) {
            var plans = AnvilRecipe.getAll(anvil.getLevel(), piece.stack(), Integer.MAX_VALUE);
            String reason = "no_plan";
            if (!plans.isEmpty()) {
                reason = plans.stream().anyMatch(plan -> plan.value().isCorrectTier(tier)) ? "select_plan" : "low_tier";
            }
            cachedPlan = new PlanState(key, reason, ItemStack.EMPTY, false);
        } else {
            var result = recipe.getResultItem(anvil.getLevel().registryAccess());
            String reason = recipe.isCorrectTier(tier) ? null : "low_tier";
            boolean automatic = reason == null && AnvilRules.findAutoUniqueRecipe(anvil.getLevel(), piece.stack(), tier) != null;
            cachedPlan = new PlanState(key, reason, result, automatic);
        }
        return cachedPlan;
    }

    private static String blockedReason(AnvilBlockEntity anvil, Player player, Workpiece piece, PlanState plan) {
        if (plan.reason() != null) return plan.reason();
        if (!plan.automatic() && !player.getUUID().equals(piece.smith())) return "select_plan";
        if (!canWork(piece.stack())) return "cold";
        if (!hasHammer(anvil, player)) return "no_hammer";
        if (piece.version() == 0 || piece.forging().target() < 0) return "syncing";
        return null;
    }

    private static void refreshButton(Workpiece piece, PlanState plan, String reason) {
        boolean running = task != null;
        boolean locked = running || inFlight != null;
        String tooltipKey = reason == null ? "start.tooltip" : reason;
        if (running) tooltipKey = "stop.tooltip";
        else if (locked) tooltipKey = "syncing";
        boolean bloomChain = (running && task.allowBloomChain()) || AnvilRules.startsBloomChain(piece.itemId(), plan.result());
        var state = new ButtonState(plan.result(), tooltipKey, running, locked, bloomChain);
        if (state.equals(cachedButton)) return;
        if (cachedButton == null || locked != cachedButton.locked()) {
            for (var child : screen.children()) {
                if (child instanceof AnvilStepButton stepButton) stepButton.active = !locked;
            }
        }
        cachedButton = state;
        forgeButton.active = running || (!locked && reason == null);
        forgeButton.setMessage(Component.translatable(TEXT + (running ? "stop" : "start")));
        var tooltip = Component.empty();
        if (!state.result().isEmpty()) {
            tooltip.append(Component.translatable(TEXT + "target", state.result().getHoverName())).append("\n");
        }
        tooltip.append(Component.translatable(TEXT + state.tooltipKey()));
        if (state.bloomChain()) {
            tooltip.append("\n").append(Component.translatable(TEXT + "bloom_chain"));
        }
        forgeButton.setTooltip(Tooltip.create(tooltip));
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
        int border = task != null ? 0xFF3CE6A0 : 0xFFFFD84D;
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

    private static boolean canWork(ItemStack stack) {
        var heat = HeatCapability.get(stack);
        return heat == null || heat.canWork();
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        tickCounter++;
        update(true);
    }

    private static void receiveStrikeReceipt(StrikeReceipt result) {
        if (inFlight == null || inFlight.strikeId() != result.strikeId()) return;
        receipt = result;
        update(false);
    }

    private static void update(boolean sendNext) {
        if (screen == null) return;
        var mc = Minecraft.getInstance();
        if (mc.screen != screen || mc.player == null) {
            close(screen);
            return;
        }
        var menu = screen.getMenu();
        var anvil = menu.getBlockEntity();
        var piece = readWorkpiece(anvil);
        var plan = planState(anvil, piece);
        String reason = blockedReason(anvil, mc.player, piece, plan);
        if (task != null && (!mc.isWindowActive() || mc.player.containerMenu != menu || !menu.stillValid(mc.player)
                || (task.matches(piece) && reason != null))) {
            stop();
        }
        settleStrike(anvil, mc.player, piece, plan);
        if (sendNext && task != null && inFlight == null) advance(piece, reason);
        refreshButton(piece, plan, reason);
    }

    private static void advance(Workpiece piece, String reason) {
        if (!task.matches(piece) || reason != null) {
            stop();
            return;
        }
        if (tickCounter - lastSentTick < STEP_INTERVAL_TICKS) return;

        var forging = piece.forging();
        var next = solve(forging, piece.recipe());
        if (next == null) {
            stop();
            return;
        }
        lastSentTick = tickCounter;
        inFlight = new AnvilStepPacket(task.containerId(), task.anvilPos(), next.ordinal(), task.itemId(),
            forging.work(), forging.totalWorked(), task.recipeId(), task.workpieceVersion(), lastSentTick);
        PacketDistributor.sendToServer(inFlight);
    }

    private static void settleStrike(AnvilBlockEntity anvil, Player player, Workpiece piece, PlanState plan) {
        if (inFlight == null) return;
        long elapsed = tickCounter - lastSentTick;
        if (elapsed >= UNLOCK_TIMEOUT_TICKS || (receipt != null && receipt.result() == StrikeResult.REJECTED)) {
            stop();
            clearStrike();
            return;
        }

        if (task != null && task.allowBloomChain()) {
            var confirmation = receipt == null ? null : receipt.continuation().orElse(null);
            if (confirmation != null || (receipt == null && AnvilRules.REFINED_IRON_BLOOM.equals(piece.itemId()))) {
                if (awaitBloom(anvil, player, piece, plan, confirmation)) return;
                stop();
            }
        }

        boolean replaced = piece.version() != inFlight.workpieceVersion();
        if (receipt == null) {
            if (replaced) {
                // The server rejects queued strikes for the previous workpiece version.
                stop();
                clearStrike();
            } else if (elapsed >= ACK_TIMEOUT_TICKS || (task != null && !task.matches(piece))) {
                // Keep the lock during the grace period while the strike can still settle.
                stop();
            }
            return;
        }

        if (receipt.result() == StrikeResult.COMPLETED) {
            stop();
            if (!replaced) return;
        } else if (!replaced && inFlight.expectedItemId().equals(piece.itemId())) {
            // The matching receipt confirms the strike. The counters only tell us when the client has caught up.
            var forging = piece.forging();
            if (forging.work() == inFlight.expectedWork() && forging.totalWorked() == inFlight.expectedTotalWorked()) {
                if (elapsed >= ACK_TIMEOUT_TICKS) stop();
                return;
            }
            var step = ForgeStep.VALUES[inFlight.stepOrdinal()];
            if (forging.work() != inFlight.expectedWork() + step.step()
                    || forging.totalWorked() != inFlight.expectedTotalWorked() + 1) stop();
        } else {
            stop();
        }
        clearStrike();
    }

    private static boolean awaitBloom(AnvilBlockEntity anvil, Player player, Workpiece piece, PlanState plan,
            BloomContinuation confirmation) {
        if (piece.stack().isEmpty() || !canWork(piece.stack()) || !hasHammer(anvil, player)) return false;
        boolean refined = AnvilRules.REFINED_IRON_BLOOM.equals(piece.itemId());
        if (!refined && !task.matches(piece)) return false;
        if (refined && (piece.forging().work() != 0 || piece.forging().totalWorked() != 0)) return false;

        if (confirmation != null) {
            if (piece.version() != task.workpieceVersion() && piece.version() != confirmation.workpieceVersion()) return false;
            if (refined && piece.version() == confirmation.workpieceVersion()
                    && confirmation.recipeId().equals(piece.recipeId()) && piece.forging().target() >= 0
                    && plan.reason() == null && AnvilRules.WROUGHT_IRON_INGOT.equals(AnvilRules.itemId(plan.result()))) {
                task = new ForgeTask(task.containerId(), task.anvilPos(), piece.version(), piece.itemId(), piece.recipeId(), false);
                clearStrike();
                return true;
            }
        }
        // Either the slot update or the receipt can arrive first. Accept aligned data on the deadline tick.
        if (bloomSyncDeadline == 0) bloomSyncDeadline = tickCounter + BLOOM_SYNC_TICKS;
        return tickCounter < bloomSyncDeadline;
    }

    private static void clearStrike() {
        inFlight = null;
        receipt = null;
        bloomSyncDeadline = 0;
    }

    private static void stop() {
        task = null;
    }
}
