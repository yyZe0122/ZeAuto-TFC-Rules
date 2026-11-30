package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import local.mcmod.rules.CombatEquipment;
import net.dries007.tfc.common.entities.misc.ThrownJavelin;
import net.dries007.tfc.common.items.JavelinItem;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = JavelinItem.class, remap = false)
abstract class JavelinDamageMixin {
    @ModifyReturnValue(method = "getThrownDamage()F", at = @At("RETURN"))
    private float mcmod$tierDamage(float original) {
        return CombatEquipment.javelinBaseThrownDamage((JavelinItem) (Object) this);
    }

    @WrapOperation(method = "releaseUsing(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;I)V",
        at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/util/Helpers;damageItem("
            + "Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/InteractionHand;)V"))
    private void mcmod$snapshotBeforeWear(ItemStack stack, LivingEntity entity, InteractionHand hand,
                                          Operation<Void> original, @Share("javelinDamage") LocalFloatRef damage) {
        // The last point of durability can consume the firing stack before the entity is constructed.
        damage.set(CombatEquipment.javelinThrownDamage(stack));
        original.call(stack, entity, hand);
    }

    @WrapOperation(method = "releaseUsing(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;I)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean mcmod$savePlayerShot(Level level, Entity shot, Operation<Boolean> original,
                                        @Share("javelinDamage") LocalFloatRef damage) {
        if (shot instanceof ThrownJavelin)
            shot.getPersistentData().putFloat(CombatEquipment.JAVELIN_DAMAGE, damage.get());
        return original.call(level, shot);
    }
}
