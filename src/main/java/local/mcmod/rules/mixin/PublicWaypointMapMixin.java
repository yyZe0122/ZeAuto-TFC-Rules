package local.mcmod.rules.mixin;

import java.util.ArrayList;
import local.mcmod.rules.client.PublicWaypointClient;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xaero.map.gui.GuiMap;
import xaero.map.gui.dropdown.rightclick.RightClickOption;

@Mixin(value = GuiMap.class, remap = false)
abstract class PublicWaypointMapMixin {
    @Shadow private int rightClickX;
    @Shadow private int rightClickY;
    @Shadow private int rightClickZ;
    @Shadow private ResourceKey<Level> rightClickDim;

    @Inject(method = "getRightClickOptions", at = @At("RETURN"))
    private void mcmod$addPublicWaypointOption(CallbackInfoReturnable<ArrayList<RightClickOption>> cir) {
        PublicWaypointClient.addMapOption((GuiMap) (Object) this, cir.getReturnValue(), rightClickDim, rightClickX, rightClickY, rightClickZ);
    }
}
