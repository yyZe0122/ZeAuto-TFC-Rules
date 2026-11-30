package local.mcmod.rules.mixin;

import com.bobmowzie.mowziesmobs.server.entity.effects.EntityIceBreath;
import com.bobmowzie.mowziesmobs.server.entity.frostmaw.EntityFrostmaw;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = EntityIceBreath.class, remap = false)
abstract class FrostmawIceBreathMixin {
    @Unique private static final String mcmod$lastFrostmawTick = "mc_mod_last_frostmaw_tick";

    @WrapOperation(method = "hitEntities()V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean mcmod$breathHit(Entity target, DamageSource oldSource, float amount, Operation<Boolean> original) {
        var breath = (EntityIceBreath) (Object) this;
        var caster = breath.getCaster();
        var source = new DamageSource(oldSource.typeHolder(), breath, caster);
        if (caster instanceof EntityFrostmaw && target instanceof Player player) {
            long now = player.level().getGameTime();
            var data = player.getPersistentData();
            long last = data.getLong(mcmod$lastFrostmawTick);
            if (data.contains(mcmod$lastFrostmawTick) && now >= last && now - last < 10) return false;
            boolean hit = original.call(target, source, 1.5f);
            if (hit) data.putLong(mcmod$lastFrostmawTick, now);
            return hit;
        }
        return original.call(target, source, caster instanceof Player ? 1.0f : amount);
    }
}
