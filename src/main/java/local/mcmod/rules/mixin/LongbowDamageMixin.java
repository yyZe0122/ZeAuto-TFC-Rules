package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import local.mcmod.rules.CombatEquipment;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.xiyu.spartanweaponryunofficial.item.LongbowItem;

@Mixin(value = LongbowItem.class, remap = false)
abstract class LongbowDamageMixin {
    @Unique private static final ResourceLocation mcmod$woodenLongbow =
        ResourceLocation.fromNamespaceAndPath("spartan_weaponry_unofficial", "longbow_wooden_strengthened");

    @WrapOperation(method = "releaseUsing(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;I)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean mcmod$snapshotArrow(Level level, Entity shot, Operation<Boolean> original, @Local(index = 9) int chargeTicks) {
        if (BuiltInRegistries.ITEM.getKey((LongbowItem) (Object) this).equals(mcmod$woodenLongbow)) {
            float pull = Math.min(1f, chargeTicks / 20f);
            // Power still applies through the stored firing stack in AbstractArrow.
            CombatEquipment.manageArrow(shot, CombatEquipment.longbowFullDamage() * pull);
        }
        return original.call(level, shot);
    }
}
