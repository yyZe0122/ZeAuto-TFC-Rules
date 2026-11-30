package local.mcmod.rules;

import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.function.Consumer;
import net.dries007.tfc.common.blockentities.AnvilBlockEntity;
import net.dries007.tfc.common.component.forge.ForgeStep;
import net.dries007.tfc.common.component.forge.ForgingCapability;
import net.dries007.tfc.common.container.AnvilContainer;
import net.dries007.tfc.common.recipes.AnvilRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record AnvilStepPacket(
    int containerId,
    BlockPos anvilPos,
    int stepOrdinal,
    ResourceLocation expectedItemId,
    int expectedWork,
    int expectedTotalWorked,
    ResourceLocation expectedRecipeId,
    long workpieceVersion,
    long strikeId
) implements CustomPacketPayload {
    private static final Type<AnvilStepPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("mc_mod_rules", "anvil_step"));
    private static Consumer<StrikeReceipt> receiptHandler = receipt -> {};
    private static final StreamCodec<ByteBuf, AnvilStepPacket> CODEC = new StreamCodec<>() {
        @Override
        public AnvilStepPacket decode(ByteBuf buf) {
            return new AnvilStepPacket(
                ByteBufCodecs.VAR_INT.decode(buf),
                BlockPos.STREAM_CODEC.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),
                ResourceLocation.STREAM_CODEC.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),
                ResourceLocation.STREAM_CODEC.decode(buf),
                ByteBufCodecs.VAR_LONG.decode(buf),
                ByteBufCodecs.VAR_LONG.decode(buf)
            );
        }

        @Override
        public void encode(ByteBuf buf, AnvilStepPacket step) {
            ByteBufCodecs.VAR_INT.encode(buf, step.containerId());
            BlockPos.STREAM_CODEC.encode(buf, step.anvilPos());
            ByteBufCodecs.VAR_INT.encode(buf, step.stepOrdinal());
            ResourceLocation.STREAM_CODEC.encode(buf, step.expectedItemId());
            ByteBufCodecs.VAR_INT.encode(buf, step.expectedWork());
            ByteBufCodecs.VAR_INT.encode(buf, step.expectedTotalWorked());
            ResourceLocation.STREAM_CODEC.encode(buf, step.expectedRecipeId());
            ByteBufCodecs.VAR_LONG.encode(buf, step.workpieceVersion());
            ByteBufCodecs.VAR_LONG.encode(buf, step.strikeId());
        }
    };

    @Override public Type<AnvilStepPacket> type() { return TYPE; }

    public static void registerClientReceiptHandler(Consumer<StrikeReceipt> handler) {
        receiptHandler = handler;
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("3");
        registrar.playToServer(TYPE, CODEC, (req, ctx) -> req.handle((ServerPlayer) ctx.player()));
        registrar.playToClient(StrikeReceipt.TYPE, StrikeReceipt.CODEC, (result, ctx) -> receiptHandler.accept(result));
    }

    private void handle(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, applyStrike(player));
    }

    private StrikeReceipt applyStrike(ServerPlayer player) {
        if (!(player.containerMenu instanceof AnvilContainer menu) || menu.containerId != containerId()
                || !menu.stillValid(player)) return receipt(StrikeResult.REJECTED);
        var step = ForgeStep.valueOf(stepOrdinal());
        if (step == null) return receipt(StrikeResult.REJECTED);
        var anvil = menu.getBlockEntity();
        var job = (AnvilJob) anvil;
        if (anvil.getLevel() != player.serverLevel() || !anvilPos().equals(anvil.getBlockPos()) || workpieceVersion() == 0
                || job.mcmod$workpieceVersion() != workpieceVersion()) return receipt(StrikeResult.REJECTED);
        var stack = anvil.getInventory().getStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN);
        if (stack.isEmpty() || !AnvilRules.itemId(stack).equals(expectedItemId())) return receipt(StrikeResult.REJECTED);
        var forging = anvil.getMainInputForging();
        if (forging.work() != expectedWork() || forging.totalWorked() != expectedTotalWorked()) return receipt(StrikeResult.REJECTED);
        var recipe = forging.getRecipe();
        if (recipe == null || !expectedRecipeId().equals(AnvilRecipe.getId(recipe))) return receipt(StrikeResult.REJECTED);

        anvil.work(player, step);
        // work() uses its own Forging wrapper. Read the struck stack again, even if it left the slot.
        if (ForgingCapability.get(stack).totalWorked() != expectedTotalWorked() + 1) return receipt(StrikeResult.REJECTED);
        long outputVersion = job.mcmod$workpieceVersion();
        var output = anvil.getInventory().getStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN);
        if (outputVersion == workpieceVersion() || output.isEmpty()) return receipt(StrikeResult.APPLIED);
        return new StrikeReceipt(strikeId(), StrikeResult.COMPLETED, bloomContinuation(anvil, recipe, output, outputVersion));
    }

    private StrikeReceipt receipt(StrikeResult result) {
        return new StrikeReceipt(strikeId(), result, Optional.empty());
    }

    private Optional<BloomContinuation> bloomContinuation(AnvilBlockEntity anvil, AnvilRecipe recipe, ItemStack output, long outputVersion) {
        if (!AnvilRules.RAW_IRON_BLOOM.equals(expectedItemId())
                || !AnvilRules.REFINED_IRON_BLOOM.equals(AnvilRules.itemId(output))) return Optional.empty();
        var level = anvil.getLevel();
        if (!AnvilRules.startsBloomChain(expectedItemId(), recipe.getResultItem(level.registryAccess()))) return Optional.empty();
        var next = AnvilRules.findAutoUniqueRecipe(level, output, anvil.getTier());
        if (next == null || next.value() != anvil.getMainInputForging().getRecipe()
                || !AnvilRules.WROUGHT_IRON_INGOT.equals(AnvilRules.itemId(next.value().getResultItem(level.registryAccess())))) {
            return Optional.empty();
        }
        return Optional.of(new BloomContinuation(outputVersion, next.id()));
    }

    public enum StrikeResult {
        REJECTED, APPLIED, COMPLETED
    }

    public record BloomContinuation(long workpieceVersion, ResourceLocation recipeId) {
        private static final StreamCodec<ByteBuf, BloomContinuation> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, BloomContinuation::workpieceVersion,
            ResourceLocation.STREAM_CODEC, BloomContinuation::recipeId,
            BloomContinuation::new);
    }

    public record StrikeReceipt(long strikeId, StrikeResult result, Optional<BloomContinuation> continuation) implements CustomPacketPayload {
        private static final Type<StrikeReceipt> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath("mc_mod_rules", "anvil_strike_receipt"));
        private static final StreamCodec<ByteBuf, StrikeResult> RESULT_CODEC =
            ByteBufCodecs.idMapper(id -> StrikeResult.values()[id], StrikeResult::ordinal);
        private static final StreamCodec<ByteBuf, StrikeReceipt> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, StrikeReceipt::strikeId,
            RESULT_CODEC, StrikeReceipt::result,
            ByteBufCodecs.optional(BloomContinuation.CODEC), StrikeReceipt::continuation,
            StrikeReceipt::new);

        @Override public Type<StrikeReceipt> type() { return TYPE; }
    }
}
