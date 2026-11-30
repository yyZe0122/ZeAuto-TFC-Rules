package local.mcmod.rules;

import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record ArraySignal(Optional<BlockPos> core) implements CustomPacketPayload {
    public static final int RADIUS = 128;
    private static final Type<ArraySignal> TYPE = new Type<>(AncientArrays.id("array_signal"));
    private static final StreamCodec<ByteBuf, ArraySignal> CODEC =
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC).map(ArraySignal::new, ArraySignal::core);
    private static final Map<ServerPlayer, BlockPos> LAST_SENT = new WeakHashMap<>();
    public static Optional<BlockPos> visible = Optional.empty();

    public Type<ArraySignal> type() { return TYPE; }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (signal, context) -> visible = signal.core());
    }

    static void update(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || (player.tickCount + player.getId()) % 10 != 0) return;
        BlockPos near = player.level().dimension() == Level.OVERWORLD ? nearby(player) : null;
        if (LAST_SENT.containsKey(player) && Objects.equals(near, LAST_SENT.get(player))) return;
        LAST_SENT.put(player, near);
        if (near != null) {
            player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.AMBIENT, 0.65f, 1f);
            player.displayClientMessage(Component.translatable("mc_mod_rules.array.nearby"), true);
        }
        PacketDistributor.sendToPlayer(player, new ArraySignal(Optional.ofNullable(near)));
    }

    private static BlockPos nearby(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        ArrayLayout layout = ArrayLayout.get(level);
        if (layout == null) return null;
        int x = player.getBlockX(), z = player.getBlockZ();
        for (int rx = layout.regionX((x - RADIUS) >> 4); rx <= layout.regionX((x + RADIUS) >> 4); rx++) {
            for (int rz = layout.regionZ((z - RADIUS) >> 4); rz <= layout.regionZ((z + RADIUS) >> 4); rz++) {
                BlockPos base = layout.coreAt(rx, rz);
                if (base != null && withinRadius(player, base)
                        && level.getChunkSource().getChunkNow(base.getX() >> 4, base.getZ() >> 4) != null
                        && AncientArrays.unavailable(level, base) == null) return base;
            }
        }
        return null;
    }

    private static boolean withinRadius(ServerPlayer player, BlockPos base) {
        double dx = base.getX() + 0.5 - player.getX(), dz = base.getZ() + 0.5 - player.getZ();
        return dx * dx + dz * dz <= RADIUS * RADIUS;
    }

}
