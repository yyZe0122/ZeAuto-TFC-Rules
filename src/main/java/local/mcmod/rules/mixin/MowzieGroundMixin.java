package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "com.bobmowzie.mowziesmobs.server.entity.MowzieEntity", remap = false)
abstract class MowzieGroundMixin {
    @WrapOperation(method = "spawnPredicate", at = @At(value = "INVOKE", target = "Ljava/util/List;contains(Ljava/lang/Object;)Z"))
    private static boolean mcmod$soil(List<?> allowed, Object value, Operation<Boolean> original) {
        if (original.call(allowed, value)) return true;
        if (!(value instanceof String id) || !id.startsWith("tfc:")) return false;
        String equivalent = switch (id.split("/", 2)[0]) {
            case "tfc:grass" -> "grass_block"; case "tfc:dirt" -> "dirt"; case "tfc:mud" -> "mud";
            case "tfc:sand" -> "sand"; default -> id.startsWith("tfc:rock/raw/") ? "stone" : "";
        };
        return !equivalent.isEmpty() && (allowed.contains(equivalent) || allowed.contains("minecraft:" + equivalent));
    }
}
