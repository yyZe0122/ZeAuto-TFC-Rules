package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import local.mcmod.rules.SurvivalEquipment;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Mob.class)
abstract class MonsterEquipmentDropMixin {
    @Shadow protected abstract float getEquipmentDropChance(EquipmentSlot slot);

    @WrapOperation(method = {"dropCustomDeathLoot", "equipItemIfPossible"}, at = @At(value = "INVOKE", target =
        "Lnet/minecraft/world/entity/Mob;spawnAtLocation(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private ItemEntity mcmod$spawnedEquipment(Mob mob, ItemStack stack, Operation<ItemEntity> original, @Local EquipmentSlot slot) {
        boolean pickedUp = getEquipmentDropChance(slot) > 1f;
        ItemEntity dropped = original.call(mob, pickedUp ? stack : SurvivalEquipment.equippedReward(mob,stack));
        if (pickedUp && dropped != null) dropped.getPersistentData().putBoolean("mcmod_returned_equipment", true);
        return dropped;
    }
}
