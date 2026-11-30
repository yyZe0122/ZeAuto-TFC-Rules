package local.mcmod.rules.mixin;

import local.mcmod.rules.CombatEquipment;
import net.mcreator.borninchaosv.procedures.PhantomBombEntityPriObnovlieniiTikaSushchnostiProcedure;
import net.mcreator.borninchaosv.procedures.PhantomBombProjectileKoghdaSnariadPopadaietVBlokProcedure;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = PhantomBombProjectileKoghdaSnariadPopadaietVBlokProcedure.class, remap = false)
abstract class PhantomBombImpactMixin {
    @Redirect(method = "execute(Lnet/minecraft/world/level/LevelAccessor;DDD)V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/Level;explode(Lnet/minecraft/world/entity/Entity;DDDF"
            + "Lnet/minecraft/world/level/Level$ExplosionInteraction;)Lnet/minecraft/world/level/Explosion;"))
    private static Explosion mcmod$capBlast(Level level, Entity source, double x, double y, double z, float radius,
                                           Level.ExplosionInteraction interaction) {
        return CombatEquipment.phantomBombExplosion(level, source, x, y, z, radius, interaction);
    }
}

@Mixin(value = PhantomBombEntityPriObnovlieniiTikaSushchnostiProcedure.class, remap = false)
abstract class PhantomBombFollowupMixin {
    @Redirect(method = "execute(Lnet/minecraft/world/level/LevelAccessor;DDDLnet/minecraft/world/entity/Entity;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;explode(Lnet/minecraft/world/entity/Entity;DDDF"
            + "Lnet/minecraft/world/level/Level$ExplosionInteraction;)Lnet/minecraft/world/level/Explosion;"))
    private static Explosion mcmod$capBlast(Level level, Entity source, double x, double y, double z, float radius,
                                           Level.ExplosionInteraction interaction) {
        return CombatEquipment.phantomBombExplosion(level, source, x, y, z, radius, interaction);
    }
}
