package local.mcmod.rules.mixin;

import java.util.ArrayList;
import local.mcmod.rules.client.PublicWaypointClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xaero.map.gui.IRightClickableElement;
import xaero.map.gui.dropdown.rightclick.RightClickOption;
import xaero.map.mods.gui.Waypoint;
import xaero.map.mods.gui.WaypointReader;

@Mixin(value = WaypointReader.class, remap = false)
abstract class PublicWaypointReaderMixin {
    @Inject(method = "getRightClickOptions(Lxaero/map/mods/gui/Waypoint;Lxaero/map/gui/IRightClickableElement;)Ljava/util/ArrayList;",
        at = @At("HEAD"), cancellable = true)
    private void mcmod$publicWaypointMenu(Waypoint element, IRightClickableElement target,
            CallbackInfoReturnable<ArrayList<RightClickOption>> cir) {
        if (!PublicWaypointClient.isPublic(element)) return;
        var custom = PublicWaypointClient.buildPublicOptions(element, target);
        if (custom != null) cir.setReturnValue(custom);
    }

    @Inject(method = "getRightClickOptions(Lxaero/map/mods/gui/Waypoint;Lxaero/map/gui/IRightClickableElement;)Ljava/util/ArrayList;",
        at = @At("RETURN"))
    private void mcmod$uploadLocalWaypoint(Waypoint element, IRightClickableElement target,
            CallbackInfoReturnable<ArrayList<RightClickOption>> cir) {
        PublicWaypointClient.addUploadOption(element, target, cir.getReturnValue());
    }
}
