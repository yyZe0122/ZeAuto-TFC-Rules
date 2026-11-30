package local.mcmod.rules;

import io.netty.buffer.ByteBuf;
import net.dries007.tfc.common.blockentities.AnvilBlockEntity;
import net.dries007.tfc.common.component.forge.ForgeStep;
import net.dries007.tfc.common.container.AnvilContainer;
import net.dries007.tfc.common.recipes.AnvilRecipe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record AnvilStepPacket(
    int containerId,
    int stepOrdinal,
    ResourceLocation expectedItemId,
    int expectedWork,
    int expectedTotalWorked,
    ResourceLocation expectedRecipeId,
    long workpieceVersion
) implements CustomPacketPayload {
    private static final Type<AnvilStepPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath("mc_mod_rules", "anvil_step"));
    private static final StreamCodec<ByteBuf, AnvilStepPacket> CODEC = new StreamCodec<>() {
        @Override
        public AnvilStepPacket decode(ByteBuf buf) {
            return new AnvilStepPacket(
                ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),
                ResourceLocation.STREAM_CODEC.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),
                ResourceLocation.STREAM_CODEC.decode(buf),
                ByteBufCodecs.VAR_LONG.decode(buf)
            );
        }

        @Override
        public void encode(ByteBuf buf, AnvilStepPacket step) {
            ByteBufCodecs.VAR_INT.encode(buf, step.containerId());
            ByteBufCodecs.VAR_INT.encode(buf, step.stepOrdinal());
            ResourceLocation.STREAM_CODEC.encode(buf, step.expectedItemId());
            ByteBufCodecs.VAR_INT.encode(buf, step.expectedWork());
            ByteBufCodecs.VAR_INT.encode(buf, step.expectedTotalWorked());
            ResourceLocation.STREAM_CODEC.encode(buf, step.expectedRecipeId());
            ByteBufCodecs.VAR_LONG.encode(buf, step.workpieceVersion());
        }
    };

    @Override public Type<AnvilStepPacket> type() { return TYPE; }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(TYPE, CODEC, (req, ctx) -> req.handle((ServerPlayer) ctx.player()));
    }

    private void handle(ServerPlayer player) {
        if (!(player.containerMenu instanceof AnvilContainer menu) || menu.containerId != containerId()
                || !menu.stillValid(player)) return;
        var step = ForgeStep.valueOf(stepOrdinal());
        if (step == null) return;
        var anvil = menu.getBlockEntity();
        var job = (AnvilJob) anvil;
        if (anvil.getLevel() != player.serverLevel() || workpieceVersion() == 0
                || job.mcmod$workpieceVersion() != workpieceVersion()) return;
        var stack = anvil.getInventory().getStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN);
        if (stack.isEmpty() || !BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(expectedItemId())) return;
        var forging = anvil.getMainInputForging();
        if (forging.work() != expectedWork() || forging.totalWorked() != expectedTotalWorked()) return;
        var recipe = forging.getRecipe();
        if (recipe == null) {
            var unique = AnvilRules.findAutoUniqueRecipe(player.serverLevel(), stack, anvil.getTier());
            if (unique == null || !unique.id().equals(expectedRecipeId())) return;
            forging.setRecipe(unique, anvil.getInventory());
            job.mcmod$bumpWorkpieceVersion();
        } else if (!expectedRecipeId().equals(AnvilRecipe.getId(recipe))) {
            return;
        }
        anvil.work(player, step);
    }
}
