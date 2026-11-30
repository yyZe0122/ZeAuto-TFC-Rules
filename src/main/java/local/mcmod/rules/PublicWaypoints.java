package local.mcmod.rules;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class PublicWaypoints extends SavedData {
    static final int MAX_ENTRIES = 500;
    public static final int MAX_NAME = 64;
    public static final int MAX_INITIALS = 4;
    public static final int COLOR_COUNT = 21;
    static final int MAX_AUTHOR = 64;
    private static final int MAX_COORD = 30_000_000;
    private static final Factory<PublicWaypoints> FACTORY = new Factory<>(PublicWaypoints::new, PublicWaypoints::load, null);

    public record Entry(
        UUID id,
        ResourceLocation dimension,
        int x,
        int y,
        boolean yIncluded,
        int z,
        String name,
        String initials,
        int color,
        String author
    ) {}

    private final Map<UUID, Entry> entries = new LinkedHashMap<>();

    private static PublicWaypoints get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, "mc_mod_public_waypoints");
    }

    static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        PublicWaypointPackets.sendSnapshot(player, get(player.server).entries.values());
    }

    static void upsert(ServerPlayer player, PublicWaypointPackets.Upsert req) {
        var server = player.server;
        if (!validCoordinates(req.x(), req.y(), req.z())
                || server.getLevel(ResourceKey.create(Registries.DIMENSION, req.dimension())) == null) return;
        String name = truncate(req.name().trim(), MAX_NAME);
        if (name.isEmpty()) return;
        String initials = normalizeInitials(req.initials(), name);
        int color = Math.floorMod(req.color(), COLOR_COUNT);
        var data = get(server);
        var editId = req.id().orElse(null);
        if (data.hasDuplicate(req.dimension(), req.x(), req.z(), name, editId)) {
            player.displayClientMessage(Component.translatable("mc_mod_rules.public_waypoints.duplicate", name), true);
            return;
        }
        if (editId != null) {
            var existing = data.entries.get(editId);
            if (existing == null) return;
            var updated = new Entry(existing.id(), req.dimension(), req.x(), req.y(), req.yIncluded(), req.z(),
                name, initials, color, existing.author());
            data.entries.put(updated.id(), updated);
            data.setDirty();
            PublicWaypointPackets.broadcast(PublicWaypointPackets.UPSERT, List.of(updated));
            player.displayClientMessage(Component.translatable("mc_mod_rules.public_waypoints.updated", name), true);
            return;
        }
        if (data.entries.size() >= MAX_ENTRIES) {
            player.displayClientMessage(Component.translatable("mc_mod_rules.public_waypoints.limit", MAX_ENTRIES), true);
            return;
        }
        var created = new Entry(UUID.randomUUID(), req.dimension(), req.x(), req.y(), req.yIncluded(), req.z(),
            name, initials, color, truncate(player.getGameProfile().getName(), MAX_AUTHOR));
        data.entries.put(created.id(), created);
        data.setDirty();
        PublicWaypointPackets.broadcast(PublicWaypointPackets.UPSERT, List.of(created));
        player.displayClientMessage(Component.translatable("mc_mod_rules.public_waypoints.added", name), true);
    }

    private boolean hasDuplicate(ResourceLocation dimension, int x, int z, String name, UUID editId) {
        for (var existing : entries.values()) {
            if (!existing.id().equals(editId) && existing.dimension().equals(dimension)
                    && existing.x() == x && existing.z() == z && existing.name().equals(name)) return true;
        }
        return false;
    }

    private static boolean validCoordinates(int x, int y, int z) {
        return x >= -MAX_COORD && x <= MAX_COORD && z >= -MAX_COORD && z <= MAX_COORD
            && y >= -2048 && y <= 2048;
    }

    public static String truncate(String text, int limit) {
        if (text.length() <= limit) return text;
        // The packet limit counts UTF-16 code units. Keep any surrogate pair at the boundary intact.
        if (limit > 0 && Character.isHighSurrogate(text.charAt(limit - 1))) limit--;
        return text.substring(0, limit);
    }

    private static String normalizeInitials(String text, String name) {
        String initials = text.trim();
        if (initials.isEmpty()) {
            initials = name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT);
        }
        return truncate(initials, MAX_INITIALS);
    }

    static void remove(ServerPlayer player, UUID id) {
        var data = get(player.server);
        var removed = data.entries.remove(id);
        if (removed == null) return;
        data.setDirty();
        PublicWaypointPackets.broadcast(PublicWaypointPackets.REMOVE, List.of(removed));
        String coords = removed.yIncluded()
            ? removed.x() + ", " + removed.y() + ", " + removed.z()
            : removed.x() + ", " + removed.z();
        player.sendSystemMessage(Component.translatable("mc_mod_rules.public_waypoints.removed", removed.name(), coords));
    }

    @Override
    public CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        var list = new ListTag();
        for (var entry : entries.values()) {
            var tag = new CompoundTag();
            tag.putUUID("Id", entry.id());
            tag.putString("Dimension", entry.dimension().toString());
            tag.putInt("X", entry.x());
            tag.putInt("Y", entry.y());
            tag.putBoolean("YIncluded", entry.yIncluded());
            tag.putInt("Z", entry.z());
            tag.putString("Name", entry.name());
            tag.putString("Initials", entry.initials());
            tag.putInt("Color", entry.color());
            tag.putString("Author", entry.author());
            list.add(tag);
        }
        root.put("Waypoints", list);
        return root;
    }

    private static PublicWaypoints load(CompoundTag root, HolderLookup.Provider registries) {
        var data = new PublicWaypoints();
        for (var raw : root.getList("Waypoints", Tag.TAG_COMPOUND)) {
            if (data.entries.size() >= MAX_ENTRIES) break;
            var tag = (CompoundTag) raw;
            if (!tag.hasUUID("Id")) continue;
            var dim = ResourceLocation.tryParse(tag.getString("Dimension"));
            if (dim == null || dim.getPath().isEmpty() || dim.toString().length() > FriendlyByteBuf.MAX_STRING_LENGTH) continue;
            int x = tag.getInt("X"), y = tag.getInt("Y"), z = tag.getInt("Z");
            String name = truncate(tag.getString("Name").trim(), MAX_NAME);
            if (!validCoordinates(x, y, z) || name.isEmpty()) continue;
            if (data.hasDuplicate(dim, x, z, name, null)) continue;
            var entry = new Entry(
                tag.getUUID("Id"),
                dim,
                x,
                y,
                tag.getBoolean("YIncluded"),
                z,
                name,
                normalizeInitials(tag.getString("Initials"), name),
                Math.floorMod(tag.getInt("Color"), COLOR_COUNT),
                truncate(tag.getString("Author"), MAX_AUTHOR)
            );
            data.entries.put(entry.id(), entry);
        }
        return data;
    }

    public static List<List<Entry>> batches(Iterable<Entry> all, int size) {
        var result = new ArrayList<List<Entry>>();
        var batch = new ArrayList<Entry>(size);
        for (var entry : all) {
            batch.add(entry);
            if (batch.size() == size) {
                result.add(batch);
                batch = new ArrayList<>(size);
            }
        }
        if (!batch.isEmpty()) result.add(batch);
        return result;
    }
}
