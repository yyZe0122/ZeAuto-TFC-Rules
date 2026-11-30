package local.mcmod.rules.mixin;

import java.util.ArrayList;
import local.mcmod.rules.ChunkMarkMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xaero.map.MapProcessor;
import xaero.map.gui.GuiMap;
import xaero.map.gui.MapTileSelection;
import xaero.map.gui.dropdown.rightclick.RightClickOption;
import xaero.map.highlight.HighlighterRegistry;
import xaero.map.mods.pac.SupportOpenPartiesAndClaims;

@Mixin(value = SupportOpenPartiesAndClaims.class, remap = false)
abstract class ChunkMarkMapMixin {
    @Inject(method = "addRightClickOptions", at = @At("HEAD"), cancellable = true)
    private void mcmod$marks(GuiMap map, ArrayList<RightClickOption> options, ResourceKey<Level> dim,
            MapTileSelection selection, MapProcessor processor, CallbackInfo ci) {
        ChunkMarkMap.menu(map, options, dim, selection);
        ci.cancel();
    }

    @Inject(method = "registerHighlighters", at = @At("HEAD"), cancellable = true)
    private void mcmod$highlight(HighlighterRegistry registry, CallbackInfo ci) {
        registry.register(new ChunkMarkMap());
        ci.cancel();
    }
}
