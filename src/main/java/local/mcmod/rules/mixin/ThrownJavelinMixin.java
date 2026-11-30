package local.mcmod.rules.mixin;

import local.mcmod.rules.CombatEquipment;
import net.dries007.tfc.common.entities.misc.ThrownJavelin;
import net.dries007.tfc.common.items.JavelinItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ThrownJavelin.class, remap = false)
abstract class ThrownJavelinMixin {
    @Inject(method = "<init>(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)V",
        at = @At("RETURN"))
    private void mcmod$snapshotMobShot(Level level, LivingEntity shooter, ItemStack stack, CallbackInfo ci) {
        // Player release captures the stack before durability is charged.
        if (!(shooter instanceof Player) && stack.getItem() instanceof JavelinItem) {
            var shot = (ThrownJavelin) (Object) this;
            shot.getPersistentData().putFloat(CombatEquipment.JAVELIN_DAMAGE, CombatEquipment.javelinThrownDamage(stack));
        }
    }

    @Inject(method = "getItemAttackDamage()F", at = @At("HEAD"), cancellable = true)
    private void mcmod$thrownDamage(CallbackInfoReturnable<Float> cir) {
        var shot = (ThrownJavelin) (Object) this;
        if (CombatEquipment.hasJavelinSnapshot(shot))
            cir.setReturnValue(shot.getPersistentData().getFloat(CombatEquipment.JAVELIN_DAMAGE));
    }
}
