package local.mcmod.rules.mixin;

import com.github.alexthe666.alexsmobs.entity.EntityTendonSegment;
import java.util.List;
import local.mcmod.rules.CombatEquipment;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EntityTendonSegment.class, remap = false)
abstract class TendonChainDamageMixin {
    @Shadow private List<Entity> previouslyTouched;

    @ModifyArg(method = "tick()V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"), index = 1)
    private float mcmod$chainDamage(float amount) {
        int index = ((EntityTendonSegment) (Object) this).getTargetsHit();
        var chain = CombatEquipment.tendonChainDamage();
        return index < chain.size() ? chain.get(index) : 0f;
    }

    @ModifyConstant(method = "tick()V", constant = @Constant(intValue = 3))
    private int mcmod$lastChainingIndex(int original) {
        // The native comparison retracts when the zero-based index is greater than this constant.
        return CombatEquipment.tendonChainDamage().size() - 2;
    }

    @Inject(method = "tick()V", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
    private void mcmod$rememberFirstTarget(CallbackInfo ci) {
        var segment = (EntityTendonSegment) (Object) this;
        if (segment.getTargetsHit() != 0) return;
        var first = segment.getToEntity();
        if (first != null && !previouslyTouched.contains(first)) previouslyTouched.add(first);
    }
}
