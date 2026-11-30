package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mobspawncontroller.natural.NaturalSpawnBoost;
import local.mcmod.rules.LateSpawns;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = NaturalSpawnBoost.class, remap = false)
abstract class NaturalSpawnCapMixin {
    @Inject(method = "beginSpawnForChunk", at = @At("RETURN"))
    private static void mcmod$begin(ServerLevel level, CallbackInfo ci) {
        LateSpawns.current().begin(level);
    }

    @Inject(method = "endSpawnForChunk", at = @At("HEAD"))
    private static void mcmod$end(CallbackInfo ci) {
        LateSpawns.current().end();
    }

    @ModifyReturnValue(method = "scaleCategoryCap", at = @At("RETURN"))
    private static int mcmod$hostileCap(int result, MobCategory category, int vanillaCap) {
        if (category == MobCategory.MONSTER && LateSpawns.current().checkingBonus) {
            return Math.max(result, (int) Math.ceil(vanillaCap * 1.25));
        }
        return result;
    }
}
