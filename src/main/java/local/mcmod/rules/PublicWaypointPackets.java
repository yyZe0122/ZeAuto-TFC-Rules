package local.mcmod.rules;

import io.netty.buffer.ByteBuf;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import local.mcmod.rules.client.PublicWaypointClient;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class PublicWaypointPackets {
    public static final byte RESET = 0, UPSERT = 1, REMOVE = 2;
    private static final int BATCH = 64;

    private static final StreamCodec<ByteBuf, PublicWaypoints.Entry> ENTRY_CODEC = new StreamCodec<>() {
        @Override
        public PublicWaypoints.Entry decode(ByteBuf buf) {
            return new PublicWaypoints.Entry(
                UUIDUtil.STREAM_CODEC.decode(buf),
                ResourceLocation.STREAM_CODEC.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.BOOL.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.stringUtf8(PublicWaypoints.MAX_NAME).decode(buf),
                ByteBufCodecs.stringUtf8(PublicWaypoints.MAX_INITIALS).decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.stringUtf8(PublicWaypoints.MAX_AUTHOR).decode(buf)
            );
        }

        @Override
        public void encode(ByteBuf buf, PublicWaypoints.Entry entry) {
            UUIDUtil.STREAM_CODEC.encode(buf, entry.id());
            ResourceLocation.STREAM_CODEC.encode(buf, entry.dimension());
            ByteBufCodecs.VAR_INT.encode(buf, entry.x());
            ByteBufCodecs.VAR_INT.encode(buf, entry.y());
            ByteBufCodecs.BOOL.encode(buf, entry.yIncluded());
            ByteBufCodecs.VAR_INT.encode(buf, entry.z());
            ByteBufCodecs.stringUtf8(PublicWaypoints.MAX_NAME).encode(buf, entry.name());
            ByteBufCodecs.stringUtf8(PublicWaypoints.MAX_INITIALS).encode(buf, entry.initials());
            ByteBufCodecs.VAR_INT.encode(buf, entry.color());
            ByteBufCodecs.stringUtf8(PublicWaypoints.MAX_AUTHOR).encode(buf, entry.author());
        }
    };

    public record Upsert(
        Optional<UUID> id,
        ResourceLocation dimension,
        int x,
        int y,
        boolean yIncluded,
        int z,
        String name,
        String initials,
        int color
    ) implements CustomPacketPayload {
        static final Type<Upsert> TYPE = new Type<>(AncientArrays.id("public_waypoint_upsert"));
        static final StreamCodec<ByteBuf, Upsert> CODEC = new StreamCodec<>() {
            @Override
            public Upsert decode(ByteBuf buf) {
                return new Upsert(
                    ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC).decode(buf),
                    ResourceLocation.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.stringUtf8(PublicWaypoints.MAX_NAME).decode(buf),
                    ByteBufCodecs.stringUtf8(PublicWaypoints.MAX_INITIALS).decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf)
                );
            }

            @Override
            public void encode(ByteBuf buf, Upsert value) {
                ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC).encode(buf, value.id());
                ResourceLocation.STREAM_CODEC.encode(buf, value.dimension());
                ByteBufCodecs.VAR_INT.encode(buf, value.x());
                ByteBufCodecs.VAR_INT.encode(buf, value.y());
                ByteBufCodecs.BOOL.encode(buf, value.yIncluded());
                ByteBufCodecs.VAR_INT.encode(buf, value.z());
                ByteBufCodecs.stringUtf8(PublicWaypoints.MAX_NAME).encode(buf, value.name());
                ByteBufCodecs.stringUtf8(PublicWaypoints.MAX_INITIALS).encode(buf, value.initials());
                ByteBufCodecs.VAR_INT.encode(buf, value.color());
            }
        };

        @Override public Type<Upsert> type() { return TYPE; }
    }

    public record Remove(UUID id) implements CustomPacketPayload {
        static final Type<Remove> TYPE = new Type<>(AncientArrays.id("public_waypoint_remove"));
        static final StreamCodec<ByteBuf, Remove> CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, Remove::id, Remove::new);
        @Override public Type<Remove> type() { return TYPE; }
    }

    public record Sync(byte op, List<PublicWaypoints.Entry> entries) implements CustomPacketPayload {
        static final Type<Sync> TYPE = new Type<>(AncientArrays.id("public_waypoints"));
        static final StreamCodec<ByteBuf, Sync> CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE, Sync::op,
            ENTRY_CODEC.apply(ByteBufCodecs.list(BATCH)), Sync::entries,
            Sync::new
        );
        @Override public Type<Sync> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(Upsert.TYPE, Upsert.CODEC, (req, ctx) -> PublicWaypoints.upsert((ServerPlayer) ctx.player(), req));
        registrar.playToServer(Remove.TYPE, Remove.CODEC, (req, ctx) -> PublicWaypoints.remove((ServerPlayer) ctx.player(), req.id()));
        registrar.playToClient(Sync.TYPE, Sync.CODEC, (sync, ctx) -> PublicWaypointClient.receive(sync));
    }

    static void sendSnapshot(ServerPlayer player, Collection<PublicWaypoints.Entry> entries) {
        PacketDistributor.sendToPlayer(player, new Sync(RESET, List.of()));
        for (var batch : PublicWaypoints.batches(entries, BATCH)) {
            PacketDistributor.sendToPlayer(player, new Sync(UPSERT, batch));
        }
    }

    static void broadcast(byte op, List<PublicWaypoints.Entry> entries) {
        PacketDistributor.sendToAllPlayers(new Sync(op, entries));
    }
}
