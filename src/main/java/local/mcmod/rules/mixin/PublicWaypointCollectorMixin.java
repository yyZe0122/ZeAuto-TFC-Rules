package local.mcmod.rules.mixin;

import java.util.List;
import local.mcmod.rules.client.PublicWaypointClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.common.HudMod;
import xaero.common.minimap.waypoints.Waypoint;
import xaero.hud.minimap.BuiltInHudModules;
import xaero.hud.minimap.common.config.option.MinimapProfiledConfigOptions;
import xaero.hud.minimap.module.MinimapSession;
import xaero.hud.minimap.waypoint.WaypointCollector;

@Mixin(value = WaypointCollector.class, remap = false)
abstract class PublicWaypointCollectorMixin {
    @Inject(method = "collect(Ljava/util/List;)V", at = @At("RETURN"))
    private void mcmod$collectPublicWaypoints(List<Waypoint> waypoints, CallbackInfo ci) {
        var session = (MinimapSession) BuiltInHudModules.MINIMAP.getCurrentSession();
        var world = session.getWorldManager().getCurrentWorld();
        if (world == null) return;
        var config = HudMod.INSTANCE.getHudConfigs().getClientConfigManager();
        if (config.getEffective(MinimapProfiledConfigOptions.WAYPOINTS_ALL_SETS)) return;
        PublicWaypointClient.collectForCustomSet(world, waypoints::add);
    }
}
