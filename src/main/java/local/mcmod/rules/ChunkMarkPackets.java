package local.mcmod.rules;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class ChunkMarkPackets {
    public static final byte REMOVED = 0, MARKED = 1, SUSPENDED = 2, RESET = 3;
    private static final int BATCH = 256;

    public record Edit(ResourceLocation dimension, long first, long last, boolean add) implements CustomPacketPayload {
        static final Type<Edit> TYPE = new Type<>(AncientArrays.id("edit_chunk_marks"));
        static final StreamCodec<ByteBuf, Edit> CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, Edit::dimension, ByteBufCodecs.VAR_LONG, Edit::first,
            ByteBufCodecs.VAR_LONG, Edit::last, ByteBufCodecs.BOOL, Edit::add, Edit::new);
        public Type<Edit> type() { return TYPE; }
    }

    public record Update(ResourceLocation dimension, byte state, List<Long> chunks) implements CustomPacketPayload {
        static final Type<Update> TYPE = new Type<>(AncientArrays.id("chunk_marks"));
        static final StreamCodec<ByteBuf, Update> CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, Update::dimension, ByteBufCodecs.BYTE, Update::state,
            ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list(BATCH)), Update::chunks, Update::new);
        public Type<Update> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(Edit.TYPE, Edit.CODEC, (edit, ctx) -> ChunkMarks.edit((ServerPlayer) ctx.player(), edit));
        registrar.playToClient(Update.TYPE, Update.CODEC, (update, ctx) -> ChunkMarkMap.receive(update));
    }

    static void reset(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new Update(Level.OVERWORLD.location(), RESET, List.of()));
    }

    static void send(ServerPlayer player, Collection<ChunkMarks.Mark> marks, byte state) {
        var batches = new HashMap<ResourceLocation, List<Long>>();
        for (var mark : marks) {
            var dim = mark.dimension().location();
            var batch = batches.computeIfAbsent(dim, ignored -> new ArrayList<>());
            batch.add(mark.chunk());
            if (batch.size() == BATCH) {
                PacketDistributor.sendToPlayer(player, new Update(dim, state, batch));
                batches.remove(dim);
            }
        }
        batches.forEach((dim, batch) -> PacketDistributor.sendToPlayer(player, new Update(dim, state, batch)));
    }
}
