package local.mcmod.rules;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import xaero.map.WorldMap;
import xaero.map.WorldMapSession;
import xaero.map.common.config.option.WorldMapProfiledConfigOptions;
import xaero.map.gui.GuiMap;
import xaero.map.gui.MapTileSelection;
import xaero.map.gui.dropdown.rightclick.RightClickOption;
import xaero.map.highlight.ChunkHighlighter;

@EventBusSubscriber(modid = "mc_mod_rules", value = Dist.CLIENT)
public final class ChunkMarkMap extends ChunkHighlighter {
    private record Region(ResourceKey<Level> dimension, int x, int z) {}
    private static final class Tiles {
        final Map<Long, Byte> states = new ConcurrentHashMap<>();
        volatile int revision;
    }
    private static final Map<Region, Tiles> regions = new ConcurrentHashMap<>();
    private static boolean ready;
    private static int revision;

    public ChunkMarkMap() { super(true); }

    public static void menu(GuiMap map, ArrayList<RightClickOption> options, ResourceKey<Level> dim, MapTileSelection selection) {
        if (!ready || dim == null || selection == null) return;
        long first = ChunkPos.asLong(selection.getLeft(), selection.getTop());
        long last = ChunkPos.asLong(selection.getRight(), selection.getBottom());
        for (boolean add : new boolean[]{true, false}) {
            var key = add ? "mc_mod_rules.chunks.add" : "mc_mod_rules.chunks.remove";
            options.add(new RightClickOption(key, options.size(), map) {
                @Override public void onAction(Screen screen) {
                    PacketDistributor.sendToServer(new ChunkMarkPackets.Edit(dim.location(), first, last, add));
                }
            });
        }
        options.add(new RightClickOption("mc_mod_rules.chunks.copy_area", options.size(), map) {
            @Override public void onAction(Screen screen) {
                var from = new ChunkPos(first);
                var to = new ChunkPos(last);
                var note = Component.translatable("mc_mod_rules.chunks.area", dim.location().toString(),
                    from.getMinBlockX(), from.getMinBlockZ(), to.getMaxBlockX(), to.getMaxBlockZ());
                var client = Minecraft.getInstance();
                client.keyboardHandler.setClipboard(note.getString());
                client.gui.setOverlayMessage(Component.translatable("mc_mod_rules.chunks.copied"), false);
            }
        });
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        ready = false;
        regions.clear();
    }

    static void receive(ChunkMarkPackets.Update update) {
        var session = WorldMapSession.getCurrentSession();
        var processor = session == null ? null : session.getMapProcessor();
        var world = processor == null ? null : processor.getMapWorld();
        if (update.state() == ChunkMarkPackets.RESET) {
            regions.clear();
            ready = true;
            if (world != null) world.clearAllCachedHighlightHashes();
            return;
        }
        var dim = ResourceKey.create(Registries.DIMENSION, update.dimension());
        var changed = new HashSet<Region>();
        for (long chunk : update.chunks()) {
            var region = new Region(dim, ChunkPos.getX(chunk) >> 5, ChunkPos.getZ(chunk) >> 5);
            var tiles = regions.computeIfAbsent(region, unused -> new Tiles());
            if (update.state() == ChunkMarkPackets.REMOVED) tiles.states.remove(chunk);
            else tiles.states.put(chunk, update.state());
            if (tiles.states.isEmpty()) regions.remove(region);
            else tiles.revision = ++revision;
            changed.add(region);
        }
        if (world != null) {
            var mapDimension = world.getDimension(dim);
            if (mapDimension != null)
                changed.forEach(r -> mapDimension.getHighlightHandler().clearCachedHash(r.x(), r.z()));
        }
    }

    private byte state(ResourceKey<Level> dim, int x, int z) {
        var tiles = regions.get(new Region(dim, x >> 5, z >> 5));
        return tiles == null || !visible() ? 0 : tiles.states.getOrDefault(ChunkPos.asLong(x, z), (byte) 0);
    }
    private static boolean visible() {
        return WorldMap.INSTANCE.getConfigs().getClientConfigManager().getEffective(WorldMapProfiledConfigOptions.OPAC_CLAIMS);
    }
    @Override public boolean regionHasHighlights(ResourceKey<Level> dim, int x, int z) {
        return regions.containsKey(new Region(dim, x, z)) && visible();
    }
    @Override public int calculateRegionHash(ResourceKey<Level> dim, int x, int z) {
        var tiles = regions.get(new Region(dim, x, z));
        if (tiles == null || !visible()) return 0;
        var config = WorldMap.INSTANCE.getConfigs().getClientConfigManager();
        return 31 * (101 * tiles.revision + config.getEffective(WorldMapProfiledConfigOptions.OPAC_CLAIMS_FILL_OPACITY))
            + config.getEffective(WorldMapProfiledConfigOptions.OPAC_CLAIMS_BORDER_OPACITY);
    }
    @Override public boolean chunkIsHighlit(ResourceKey<Level> dim, int x, int z) {
        return state(dim, x, z) != 0;
    }
    @Override protected int[] getColors(ResourceKey<Level> dim, int x, int z) {
        byte state = state(dim, x, z);
        if (state == 0) return null;
        // Xaero packs B, G, R and opacity from high to low byte.
        int color = state == ChunkMarkPackets.MARKED ? 0xACB94000 : 0x85858500;
        var config = WorldMap.INSTANCE.getConfigs().getClientConfigManager();
        resultStore[0] = color | 255 * config.getEffective(WorldMapProfiledConfigOptions.OPAC_CLAIMS_FILL_OPACITY) / 100;
        int border = color | 255 * config.getEffective(WorldMapProfiledConfigOptions.OPAC_CLAIMS_BORDER_OPACITY) / 100;
        Arrays.fill(resultStore, 1, 5, border);
        return resultStore;
    }
    @Override public Component getChunkHighlightSubtleTooltip(ResourceKey<Level> dim, int x, int z) {
        return switch (state(dim, x, z)) {
            case ChunkMarkPackets.MARKED -> Component.translatable("mc_mod_rules.chunks.mine");
            case ChunkMarkPackets.SUSPENDED -> Component.translatable("mc_mod_rules.chunks.suspended");
            default -> null;
        };
    }
    @Override public Component getChunkHighlightBluntTooltip(ResourceKey<Level> dim, int x, int z) { return null; }
    @Override public void addMinimapBlockHighlightTooltips(List<Component> tips, ResourceKey<Level> dim, int x, int z, int width) {}
}
