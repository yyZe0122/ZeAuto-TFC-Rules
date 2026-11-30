package local.mcmod.rules.mixin;

import com.bobmowzie.mowziesmobs.server.world.feature.structure.MowzieStructure;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Set;
import local.mcmod.rules.CreatureHabitats;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = MowzieStructure.class, remap = false)
abstract class MowzieStructureClimateMixin {
    @Redirect(method = "checkLocation(Lnet/minecraft/world/level/levelgen/structure/Structure$GenerationContext;Lcom/bobmowzie/mowziesmobs/server/config/ConfigHandler$GenerationConfig;Ljava/util/Set;ZZZ)Z",
        at = @At(value = "INVOKE", target = "Ljava/util/Set;contains(Ljava/lang/Object;)Z"))
    private boolean mcmod$site(Set<?> allowed, Object value, @Local(argsOnly = true) Structure.GenerationContext context,
                               @Local(index = 11) int surfaceY) {
        @SuppressWarnings("unchecked") var biome = (Holder<Biome>) value;
        return CreatureHabitats.structure(context, biome, surfaceY, allowed::contains);
    }
}
