package local.mcmod.rules.mixin;

import java.util.ArrayList;
import local.mcmod.rules.client.PublicWaypointClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xaero.common.minimap.waypoints.WaypointWorld;
import xaero.hud.minimap.world.MinimapWorld;
import xaero.map.mods.SupportXaeroMinimap;
import xaero.map.mods.gui.Waypoint;

@Mixin(value = SupportXaeroMinimap.class, remap = false)
abstract class PublicWaypointConversionMixin {
    @Shadow private WaypointWorld waypointWorld;
    @Shadow private boolean allSets;
    @Shadow public abstract Waypoint convertWaypoint(xaero.common.minimap.waypoints.Waypoint waypoint,
        boolean editable, String set, double dimScale);

    @Inject(method = "convertWaypoints(D)Ljava/util/ArrayList;", at = @At("RETURN"))
    private void mcmod$convertPublicWaypoints(double dimScale, CallbackInfoReturnable<ArrayList<Waypoint>> cir) {
        var waypoints = cir.getReturnValue();
        if (waypoints == null || allSets) return;
        PublicWaypointClient.collectForCustomSet(waypointWorld,
            waypoint -> waypoints.add(convertWaypoint(waypoint, true, MinimapWorld.DEFAULT_SET, dimScale)));
    }
}
