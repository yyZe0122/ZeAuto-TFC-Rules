package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.nukateam.ntgl.common.data.holders.AmmoHolder;
import com.nukateam.ntgl.common.foundation.entity.ProjectileEntity;
import local.mcmod.rules.CombatEquipment;
import local.mcmod.rules.CombatMobs;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ProjectileEntity.class, remap = false)
abstract class NtglProjectileMixin {
    @Shadow protected AmmoHolder ammoHolder;
    @Shadow public abstract ItemStack getWeapon();
    @Shadow public abstract Entity getOwner();

    private ResourceLocation mcmod$ammoId() {
        return ammoHolder != null ? ammoHolder.getId() : null;
    }

    @Inject(method = "getDamageSource()Lnet/minecraft/world/damagesource/DamageSource;", at = @At("HEAD"), cancellable = true)
    private void mcmod$gunDamageSource(CallbackInfoReturnable<DamageSource> cir) {
        var key = CombatEquipment.gunDamageType(getWeapon(), mcmod$ammoId());
        if (key == null) return;
        var projectile = (Entity) (Object) this;
        projectile.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolder(key)
            .ifPresent(type -> cir.setReturnValue(new DamageSource(type, projectile, getOwner())));
    }

    @WrapWithCondition(method = "onHitEntity(Lcom/nukateam/ntgl/common/util/util/math/ExtendedEntityRayTraceResult;)V",
        at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/Entity;invulnerableTime:I", opcode = Opcodes.PUTFIELD))
    private boolean mcmod$keepBossInvulnerability(Entity target, int time) {
        return time != 0 || !(target instanceof Mob mob) || CombatEquipment.gunDamageType(getWeapon(), mcmod$ammoId()) == null
            || !CombatMobs.isBoss(mob);
    }
}
