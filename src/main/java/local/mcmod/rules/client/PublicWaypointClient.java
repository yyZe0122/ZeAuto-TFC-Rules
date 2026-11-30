package local.mcmod.rules.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import local.mcmod.rules.PublicWaypointPackets;
import local.mcmod.rules.PublicWaypoints;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import xaero.common.minimap.waypoints.Waypoint;
import xaero.hud.minimap.BuiltInHudModules;
import xaero.hud.minimap.module.MinimapSession;
import xaero.hud.minimap.waypoint.WaypointColor;
import xaero.hud.minimap.waypoint.WaypointPurpose;
import xaero.hud.minimap.world.MinimapWorld;
import xaero.hud.minimap.world.container.MinimapWorldContainer;
import xaero.hud.minimap.world.container.MinimapWorldRootContainer;
import xaero.map.WorldMap;
import xaero.map.common.config.option.WorldMapProfiledConfigOptions;
import xaero.map.gui.GuiMap;
import xaero.map.gui.IRightClickableElement;
import xaero.map.gui.dropdown.rightclick.RightClickOption;
import xaero.map.gui.util.GuiUtils;
import xaero.map.mods.SupportMods;

@EventBusSubscriber(modid = "mc_mod_rules", value = Dist.CLIENT)
public final class PublicWaypointClient {
    public static final ResourceLocation ORIGIN = ResourceLocation.fromNamespaceAndPath("mc_mod_rules", "public_waypoints");
    private static final int UNKNOWN_Y = 32767;
    private static final int DEFAULT_COLOR = 11; // AQUA

    private static final Map<UUID, PublicWaypoints.Entry> ENTRIES = new LinkedHashMap<>();
    private static final Map<Waypoint, UUID> BY_WAYPOINT = new IdentityHashMap<>();
    private static final Map<UUID, ResourceLocation> SYNCED_DIMS = new HashMap<>();
    private static boolean ready;
    private static boolean dirty;
    private static MinimapWorldRootContainer lastRoot;

    private PublicWaypointClient() {}

    public static boolean isReady() { return ready; }

    public static void receive(PublicWaypointPackets.Sync sync) {
        switch (sync.op()) {
            case PublicWaypointPackets.RESET -> {
                ENTRIES.clear();
                ready = true;
                dirty = true;
            }
            case PublicWaypointPackets.UPSERT -> {
                for (var entry : sync.entries()) {
                    if (!entry.dimension().equals(SYNCED_DIMS.get(entry.id()))) removeFromXaero(entry.id());
                    ENTRIES.put(entry.id(), entry);
                }
                dirty = true;
            }
            case PublicWaypointPackets.REMOVE -> {
                for (var entry : sync.entries()) {
                    removeFromXaero(entry.id());
                    ENTRIES.remove(entry.id());
                }
                dirty = true;
            }
            default -> {
                return;
            }
        }
        syncIfPossible();
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        ready = false;
        dirty = false;
        ENTRIES.clear();
        BY_WAYPOINT.clear();
        SYNCED_DIMS.clear();
        lastRoot = null;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!ready) return;
        var root = currentRoot();
        if (root != null && (dirty || root != lastRoot)) {
            syncToXaero(root);
        }
    }

    private static MinimapWorldRootContainer currentRoot() {
        var session = (MinimapSession) BuiltInHudModules.MINIMAP.getCurrentSession();
        return session == null ? null : session.getWorldManager().getAutoRootContainer();
    }

    private static void syncIfPossible() {
        var root = currentRoot();
        if (root != null) syncToXaero(root);
    }

    private static MinimapWorldContainer dimensionContainer(MinimapWorldRootContainer root, ResourceLocation dimension) {
        var dimKey = ResourceKey.create(Registries.DIMENSION, dimension);
        var dirName = root.getSession().getDimensionHelper().getDimensionDirectoryName(dimKey);
        return root.addSubContainer(root.getPath().resolve(dirName));
    }

    private static void removeFromXaero(UUID id) {
        var oldDim = SYNCED_DIMS.remove(id);
        if (oldDim != null) {
            var bucket = dimensionContainer(lastRoot, oldDim).getThirdPartyWaypointManager().get(ORIGIN);
            // Xaero's clear() keeps overrides, and remove() needs the old waypoint to still be present.
            bucket.remove(id.toString());
        }
    }

    private static void syncToXaero(MinimapWorldRootContainer root) {
        for (var sub : root.getSubContainers()) {
            sub.getThirdPartyWaypointManager().clearOrigin(ORIGIN);
        }
        BY_WAYPOINT.clear();
        SYNCED_DIMS.clear();
        for (var entry : ENTRIES.values()) {
            var sub = dimensionContainer(root, entry.dimension());
            var bucket = sub.getThirdPartyWaypointManager().get(ORIGIN);
            var wp = new Waypoint(
                entry.x(), entry.y(), entry.z(),
                entry.name(), entry.initials(),
                WaypointColor.fromIndex(entry.color()),
                WaypointPurpose.NORMAL
            );
            wp.setYIncluded(entry.yIncluded());
            bucket.add(entry.id().toString(), wp);
            BY_WAYPOINT.put(wp, entry.id());
            SYNCED_DIMS.put(entry.id(), entry.dimension());
        }
        lastRoot = root;
        dirty = false;
        if (SupportMods.minimap()) {
            SupportMods.xaeroMinimap.requestWaypointsRefresh();
        }
    }

    public static void collectForCustomSet(MinimapWorld world, Consumer<Waypoint> collect) {
        if (MinimapWorld.DEFAULT_SET.equals(world.getCurrentWaypointSetId())) return;
        for (var bucket : world.getContainer().getThirdPartyWaypointManager().getAll()) {
            if (!ORIGIN.equals(bucket.getOriginId()) || !bucket.isEnabled()) continue;
            for (var waypoint : bucket.getWaypoints().values()) {
                if (!waypoint.isThirdPartyDeleted()) collect.accept(waypoint);
            }
            return;
        }
    }

    public static boolean isPublic(xaero.map.mods.gui.Waypoint wp) {
        return wp != null && wp.isThirdParty() && ORIGIN.equals(wp.getThirdPartyOrigin());
    }

    public static PublicWaypoints.Entry findEntry(xaero.map.mods.gui.Waypoint wp) {
        if (wp == null || !(wp.getOriginal() instanceof Waypoint raw)) return null;
        var id = BY_WAYPOINT.get(raw);
        return id == null ? null : ENTRIES.get(id);
    }

    public static void addMapOption(GuiMap map, ArrayList<RightClickOption> options,
            ResourceKey<Level> dim, int x, int y, int z) {
        if (!ready || dim == null) return;
        boolean yIncluded = y != UNKNOWN_Y;
        options.add(new RightClickOption("mc_mod_rules.public_waypoints.add", options.size(), map) {
            @Override public void onAction(Screen screen) {
                Minecraft.getInstance().setScreen(new PublicWaypointScreen(
                    screen, null, dim.location(), x, yIncluded ? y : 64, yIncluded, z, "", "", DEFAULT_COLOR
                ));
            }
        });
    }

    public static void addUploadOption(xaero.map.mods.gui.Waypoint wp, IRightClickableElement target,
            ArrayList<RightClickOption> options) {
        if (!ready || wp == null || wp.isThirdParty() || !SupportMods.minimap()
                || !(wp.getOriginal() instanceof Waypoint local)) return;
        var world = SupportMods.xaeroMinimap.getWaypointWorld();
        var dim = world == null ? null : world.getDimId();
        if (dim == null) return;
        options.add(new RightClickOption("mc_mod_rules.public_waypoints.upload", options.size(), target) {
            @Override public void onAction(Screen screen) {
                Minecraft.getInstance().setScreen(new PublicWaypointScreen(
                    screen, null, dim.location(), wp.getX(), wp.getY(), wp.isyIncluded(), wp.getZ(),
                    wp.getName(), wp.getSymbol(), local.getColor()
                ));
            }
        });
    }

    public static ArrayList<RightClickOption> buildPublicOptions(xaero.map.mods.gui.Waypoint wp, IRightClickableElement target) {
        var entry = findEntry(wp);
        if (entry == null) return null;
        var options = new ArrayList<RightClickOption>();
        var config = WorldMap.INSTANCE.getConfigs().getClientConfigManager();
        var gray = Style.EMPTY.withColor(ChatFormatting.GRAY);

        options.add(new RightClickOption(entry.name(), options.size(), target) {
            @Override public Component getDisplayName() { return Component.literal(entry.name()); }
            @Override public void onAction(Screen screen) { openEdit(screen, entry); }
        });

        String subtitle = formatSubtitle(entry, config.getEffective(WorldMapProfiledConfigOptions.COORDINATES));
        options.add(new RightClickOption(subtitle, gray, options.size(), target) {
            @Override public Component getDisplayName() { return Component.literal(subtitle).withStyle(gray); }
            @Override public void onAction(Screen screen) { openEdit(screen, entry); }
        });

        options.add(new RightClickOption("mc_mod_rules.public_waypoints.edit", options.size(), target) {
            @Override public void onAction(Screen screen) { openEdit(screen, entry); }
        });

        options.add(new RightClickOption("mc_mod_rules.public_waypoints.delete", options.size(), target) {
            @Override public void onAction(Screen screen) {
                PacketDistributor.sendToServer(new PublicWaypointPackets.Remove(entry.id()));
            }
        });

        options.add(new RightClickOption("gui.xaero_right_click_waypoint_teleport", options.size(), target) {
            @Override public void onAction(Screen screen) {
                SupportMods.xaeroMinimap.teleportToWaypoint(screen, wp);
            }
            @Override public boolean isActive() {
                return SupportMods.xaeroMinimap.canTeleport(SupportMods.xaeroMinimap.getWaypointWorld());
            }
        }.setNameFormatArgs(GuiUtils.getBoundKeyComponent("T")));

        options.add(new RightClickOption(
                wp.isDisabled() ? "gui.xaero_right_click_waypoint_enable" : "gui.xaero_right_click_waypoint_disable",
                options.size(), target) {
            @Override public void onAction(Screen screen) {
                SupportMods.xaeroMinimap.disableWaypoint(wp);
            }
        }.setNameFormatArgs(GuiUtils.getBoundKeyComponent("H")));

        return options;
    }

    private static void openEdit(Screen parent, PublicWaypoints.Entry entry) {
        Minecraft.getInstance().setScreen(new PublicWaypointScreen(
            parent, entry.id(), entry.dimension(),
            entry.x(), entry.y(), entry.yIncluded(), entry.z(),
            entry.name(), entry.initials(), entry.color()
        ));
    }

    private static String formatSubtitle(PublicWaypoints.Entry entry, boolean showCoords) {
        String author = entry.author().isEmpty() ? "" : entry.author() + " · ";
        if (!showCoords || (SupportMods.minimap() && SupportMods.xaeroMinimap.hidingWaypointCoordinates())) {
            return author + Component.translatable("mc_mod_rules.public_waypoints.coords_hidden").getString();
        }
        String yStr = entry.yIncluded() ? Integer.toString(entry.y()) : "~";
        return author + String.format("X: %d, Y: %s, Z: %d", entry.x(), yStr, entry.z());
    }
}
