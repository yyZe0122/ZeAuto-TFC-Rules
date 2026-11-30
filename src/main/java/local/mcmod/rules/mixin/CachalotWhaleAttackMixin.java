package local.mcmod.rules.mixin;

import com.github.alexthe666.alexsmobs.entity.EntityCachalotWhale;
import local.mcmod.rules.CombatProfiles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = EntityCachalotWhale.class, remap = false)
abstract class CachalotWhaleAttackMixin {
    @Unique private static final String mcmod$whale = "alexsmobs:cachalot_whale";

    @ModifyArg(method = "aiStep()V", index = 1, at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private float mcmod$impact(float original) {
        return CombatProfiles.DATA.entities().get(mcmod$whale).attack();
    }

    @ModifyArg(method = "aiStep()V", index = 1, at = @At(value = "INVOKE", ordinal = 1,
        target = "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private float mcmod$charge(float original) {
        return CombatProfiles.DATA.entities().get(mcmod$whale).heavy_attack();
    }
}
