package local.mcmod.rules;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.nbt.visitors.FieldSelector;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

public final class ChunkMarks extends SavedData {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int PLAYER_LIMIT = 2;
    private static final FieldSelector SAVED_STATUS = new FieldSelector(StringTag.TYPE, "Status");
    private static final CompletableFuture<Void> DONE = CompletableFuture.completedFuture(null);
    private static final Factory<ChunkMarks> FACTORY = new Factory<>(ChunkMarks::new, ChunkMarks::load, null);
    private static final TicketController CONTROLLER = new TicketController(AncientArrays.id("chunk_marks"),
        (level, helper) -> List.copyOf(helper.getEntityTickets().keySet()).forEach(helper::removeAllTickets));

    record Mark(ResourceKey<Level> dimension, long chunk) {}
    private record Owner(GameProfile profile, LinkedHashSet<Mark> marks) {}
    private record Ticket(UUID owner, Mark mark) {
        void set(MinecraftServer server, boolean add) {
            var level = server.getLevel(mark.dimension());
            if (level != null) CONTROLLER.forceChunk(level, owner,
                ChunkPos.getX(mark.chunk()), ChunkPos.getZ(mark.chunk()), add, true);
        }
    }

    private final Map<UUID, Owner> owners = new HashMap<>();
    // Only marks are saved. NeoForge restores no stale tickets after a crash or an empty restart.
    private final Map<UUID, Set<Mark>> wanted = new HashMap<>();
    private final LinkedHashSet<Ticket> pending = new LinkedHashSet<>();
    private final Map<UUID, CompletableFuture<Void>> edits = new HashMap<>();
    private boolean occupied;

    static void register(RegisterTicketControllersEvent event) { event.register(CONTROLLER); }

    private static ChunkMarks get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "mc_mod_chunk_marks");
    }

    static boolean nearSite(ServerLevel level, net.minecraft.world.level.levelgen.structure.BoundingBox box, int radius) {
        var dimension = level.dimension();
        for (var owner : get(level.getServer()).owners.values())
            for (var mark : owner.marks())
                if (mark.dimension().equals(dimension) && nearChunk(box, mark.chunk(), radius)) return true;
        for (long chunk : level.getForcedChunks()) if (nearChunk(box, chunk, radius)) return true;
        int spawnRadius = level.getGameRules().getInt(net.minecraft.world.level.GameRules.RULE_SPAWN_CHUNK_RADIUS);
        if (spawnRadius <= 0) return false;
        ChunkPos spawn = new ChunkPos(level.getSharedSpawnPos());
        int span = (spawnRadius + 1) * 16; // Include the outer loaded ring around the spawn ticket.
        return nearBounds(box, spawn.getMinBlockX() - span, spawn.getMinBlockZ() - span,
            spawn.getMaxBlockX() + span, spawn.getMaxBlockZ() + span, radius);
    }

    private static boolean nearChunk(net.minecraft.world.level.levelgen.structure.BoundingBox b, long chunk, int radius) {
        int minX = ChunkPos.getX(chunk) * 16, minZ = ChunkPos.getZ(chunk) * 16;
        return nearBounds(b, minX, minZ, minX + 15, minZ + 15, radius);
    }

    private static boolean nearBounds(net.minecraft.world.level.levelgen.structure.BoundingBox b,
            int minX, int minZ, int maxX, int maxZ, int radius) {
        long dx = Math.max(0, Math.max(minX - b.maxX(), b.minX() - maxX));
        long dz = Math.max(0, Math.max(minZ - b.maxZ(), b.minZ() - maxZ));
        return dx * dx + dz * dz < (long) radius * radius;
    }

    static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var server = player.server;
        var data = get(server);
        var owner = data.owners.get(player.getUUID());
        if (owner != null && !owner.profile().getName().equals(player.getGameProfile().getName())) {
            data.owners.put(player.getUUID(), new Owner(player.getGameProfile(), owner.marks()));
            data.setDirty();
        }
        if (!data.occupied) {
            data.occupied = true;
            data.owners.keySet().forEach(id -> data.reconcile(server, id));
        } else {
            data.reconcile(server, player.getUUID());
        }
        data.sendSnapshot(player);
    }

    static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var data = get(player.server);
        data.edits.remove(player.getUUID());
        if (player.server.getPlayerList().getPlayers().stream().noneMatch(other -> other != player))
            data.releaseAll(player.server);
    }

    static void stop(ServerStoppingEvent event) { get(event.getServer()).releaseAll(event.getServer()); }

    private void releaseAll(MinecraftServer server) {
        occupied = false;
        List.copyOf(wanted.keySet()).forEach(id -> reconcile(server, id));
    }

    static void tick(ServerTickEvent.Post event) {
        var data = get(event.getServer());
        // Loading a new chunk can generate terrain synchronously. Spread a large OP selection over ticks.
        for (int i = 0; i < 8 && !data.pending.isEmpty(); i++)
            data.pending.removeFirst().set(event.getServer(), true);
    }

    public static void permissionChanged(MinecraftServer server, GameProfile profile) {
        var data = get(server);
        if (!data.owners.containsKey(profile.getId())) return;
        data.reconcile(server, profile.getId());
        var player = server.getPlayerList().getPlayer(profile.getId());
        if (player != null) data.sendSnapshot(player);
    }

    public static void permissionsChanged(MinecraftServer server) {
        server.execute(() -> {
            var players = server.getPlayerList().getPlayers();
            if (players.isEmpty()) return;
            var data = get(server);
            data.owners.keySet().forEach(id -> data.reconcile(server, id));
            players.forEach(data::sendSnapshot);
        });
    }

    private void removeTicket(MinecraftServer server, UUID id, Mark mark) {
        var ticket = new Ticket(id, mark);
        if (!pending.remove(ticket)) ticket.set(server, false);
    }

    private void reconcile(MinecraftServer server, UUID id) {
        var owner = owners.get(id);
        Set<Mark> next = Set.of();
        if (occupied && owner != null) {
            boolean op = server.getPlayerList().isOp(owner.profile());
            next = new LinkedHashSet<>(op ? owner.marks() : owner.marks().stream().limit(PLAYER_LIMIT).toList());
        }
        var previous = wanted.getOrDefault(id, Set.of());
        for (var mark : previous) {
            if (!next.contains(mark)) removeTicket(server, id, mark);
        }
        for (var mark : next) {
            if (!previous.contains(mark)) pending.add(new Ticket(id, mark));
        }
        if (next.isEmpty()) wanted.remove(id);
        else wanted.put(id, next);
    }

    private void sendSnapshot(ServerPlayer player) {
        ChunkMarkPackets.reset(player);
        var owner = owners.get(player.getUUID());
        if (owner == null) return;
        var enabled = wanted.getOrDefault(player.getUUID(), Set.of());
        ChunkMarkPackets.send(player, enabled, ChunkMarkPackets.MARKED);
        if (owner.marks().size() > enabled.size())
            ChunkMarkPackets.send(player, owner.marks().stream().filter(m -> !enabled.contains(m)).toList(), ChunkMarkPackets.SUSPENDED);
    }

    static void edit(ServerPlayer player, ChunkMarkPackets.Edit edit) {
        var data = get(player.server);
        var id = player.getUUID();
        // Process selections in order so a later removal sees the result of an earlier disk check.
        var previous = data.edits.getOrDefault(id, DONE);
        var next = previous.thenComposeAsync(ignored -> {
            var current = data.connectedPlayer(player);
            return current == null ? DONE : data.prepareEdit(current, edit);
        }, player.server).exceptionallyAsync(error -> {
            LOGGER.warn("Could not process chunk mark for {} in {}", id, edit.dimension(), error);
            var current = data.connectedPlayer(player);
            if (current != null) current.sendSystemMessage(Component.translatable("mc_mod_rules.chunks.read_failed"));
            return null;
        }, player.server);
        data.edits.put(id, next);
    }

    private ServerPlayer connectedPlayer(ServerPlayer sender) {
        var current = sender.server.getPlayerList().getPlayer(sender.getUUID());
        return occupied && current != null && current.connection == sender.connection ? current : null;
    }

    private CompletableFuture<Void> prepareEdit(ServerPlayer player, ChunkMarkPackets.Edit edit) {
        var server = player.server;
        var dim = ResourceKey.create(Registries.DIMENSION, edit.dimension());
        var level = server.getLevel(dim);
        if (level == null) return DONE;
        int x0 = ChunkPos.getX(edit.first()), z0 = ChunkPos.getZ(edit.first());
        int x1 = ChunkPos.getX(edit.last()), z1 = ChunkPos.getZ(edit.last());
        if (x0 < -1875000 || z0 < -1875000 || x1 >= 1875000 || z1 >= 1875000 || x0 > x1 || z0 > z1) return DONE;
        long area = (long) (x1 - x0 + 1) * (z1 - z0 + 1);
        boolean op = server.getPlayerList().isOp(player.getGameProfile());
        if (edit.add() && !op && area > PLAYER_LIMIT) {
            player.sendSystemMessage(Component.translatable("mc_mod_rules.chunks.limit"));
            return DONE;
        }
        // Limit work per network request, independent of an operator's total quota.
        if (area > 256) {
            player.sendSystemMessage(Component.translatable("mc_mod_rules.chunks.selection"));
            return DONE;
        }
        var owner = owners.get(player.getUUID());
        Set<Mark> marked = owner == null ? Set.of() : owner.marks();
        if (marked.isEmpty() && !edit.add()) return DONE;
        var changed = new ArrayList<Mark>();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                var mark = new Mark(dim, ChunkPos.asLong(x, z));
                if (marked.contains(mark) != edit.add()) changed.add(mark);
            }
        }
        if (changed.isEmpty()) return DONE;
        if (!edit.add() || op) {
            applyEdit(player, changed, edit.add());
            return DONE;
        }
        if (!hasRoom(player, changed.size())) return DONE;
        var checks = changed.stream().map(mark -> isGenerated(level, new ChunkPos(mark.chunk()))).toList();
        return Util.sequence(checks).thenAcceptAsync(results -> {
            var current = connectedPlayer(player);
            if (current == null) return;
            if (results.contains(false)) {
                current.sendSystemMessage(Component.translatable("mc_mod_rules.chunks.ungenerated"));
                return;
            }
            if (hasRoom(current, changed.size())) applyEdit(current, changed, true);
        }, server);
    }

    private static CompletableFuture<Boolean> isGenerated(ServerLevel level, ChunkPos pos) {
        var chunks = level.getChunkSource();
        if (chunks.getChunkNow(pos.x, pos.z) != null) return CompletableFuture.completedFuture(true);
        var folder = DimensionType.getStorageFolder(level.dimension(), level.getServer().getWorldPath(LevelResource.ROOT));
        var region = folder.resolve("region").resolve("r." + pos.getRegionX() + "." + pos.getRegionZ() + ".mca");
        var scanner = chunks.chunkScanner();
        // The region scanner opens files with CREATE. Skip an absent region before asking it to read.
        return CompletableFuture.supplyAsync(() -> Files.notExists(region), Util.ioPool()).thenCompose(missing -> {
            if (missing) return CompletableFuture.completedFuture(false);
            var fields = new CollectFields(SAVED_STATUS);
            return scanner.scanChunk(pos, fields).thenApply(ignored ->
                fields.getResult() instanceof CompoundTag tag && ChunkStatus.FULL.getName().equals(tag.getString("Status")));
        });
    }

    private boolean hasRoom(ServerPlayer player, int additional) {
        var owner = owners.get(player.getUUID());
        int total = (owner == null ? 0 : owner.marks().size()) + additional;
        if (total > PLAYER_LIMIT && !player.server.getPlayerList().isOp(player.getGameProfile())) {
            player.sendSystemMessage(Component.translatable("mc_mod_rules.chunks.limit"));
            return false;
        }
        return true;
    }

    private void applyEdit(ServerPlayer player, List<Mark> changed, boolean add) {
        var id = player.getUUID();
        var owner = owners.computeIfAbsent(id, ignored -> new Owner(player.getGameProfile(), new LinkedHashSet<>()));
        var enabled = wanted.computeIfAbsent(id, ignored -> new LinkedHashSet<>());
        if (add) {
            owner.marks().addAll(changed);
            enabled.addAll(changed);
            for (var mark : changed) pending.add(new Ticket(id, mark));
        } else {
            for (var mark : changed) {
                owner.marks().remove(mark);
                if (enabled.remove(mark)) removeTicket(player.server, id, mark);
            }
            // For a demoted owner, promote the earliest suspended marks into the newly freed slots.
            if (enabled.size() < PLAYER_LIMIT && owner.marks().size() > enabled.size()) {
                var restored = new ArrayList<Mark>();
                for (var mark : owner.marks()) {
                    if (enabled.size() == PLAYER_LIMIT) break;
                    if (enabled.add(mark)) {
                        restored.add(mark);
                        pending.add(new Ticket(id, mark));
                    }
                }
                ChunkMarkPackets.send(player, restored, ChunkMarkPackets.MARKED);
            }
            if (enabled.isEmpty()) wanted.remove(id);
            if (owner.marks().isEmpty()) owners.remove(id);
        }
        setDirty();
        ChunkMarkPackets.send(player, changed, add ? ChunkMarkPackets.MARKED : ChunkMarkPackets.REMOVED);
        player.displayClientMessage(Component.translatable(add ? "mc_mod_rules.chunks.added" : "mc_mod_rules.chunks.removed", changed.size()), true);
    }

    @Override public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        var entries = new ListTag();
        for (var owner : owners.values()) {
            var entry = new CompoundTag();
            entry.putUUID("Owner", owner.profile().getId());
            entry.putString("Name", owner.profile().getName());
            var marks = new ListTag();
            for (var mark : owner.marks()) {
                var value = new CompoundTag();
                value.putString("Dimension", mark.dimension().location().toString());
                value.putLong("Chunk", mark.chunk());
                marks.add(value);
            }
            entry.put("Marks", marks);
            entries.add(entry);
        }
        root.put("Owners", entries);
        return root;
    }

    private static ChunkMarks load(CompoundTag root, HolderLookup.Provider registries) {
        var data = new ChunkMarks();
        for (var tag : root.getList("Owners", Tag.TAG_COMPOUND)) {
            var entry = (CompoundTag) tag;
            var profile = new GameProfile(entry.getUUID("Owner"), entry.getString("Name"));
            var marks = new LinkedHashSet<Mark>();
            for (var value : entry.getList("Marks", Tag.TAG_COMPOUND)) {
                var mark = (CompoundTag) value;
                var dim = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(mark.getString("Dimension")));
                marks.add(new Mark(dim, mark.getLong("Chunk")));
            }
            data.owners.put(profile.getId(), new Owner(profile, marks));
        }
        return data;
    }
}
