package local.mcmod.rules.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import xaero.hud.minimap.controls.key.MinimapKeyMappings;

@Mixin(value = MinimapKeyMappings.class, remap = false)
abstract class WaypointKeyMixin {
    // ADD_WAYPOINT is the only B binding in the pinned minimap key map.
    @ModifyConstant(method = "<clinit>", constant = @Constant(intValue = 'B'), require = 1, allow = 1)
    private static int mcmod$newWaypointKey(int oldKey) {
        return 'J';
    }
}
