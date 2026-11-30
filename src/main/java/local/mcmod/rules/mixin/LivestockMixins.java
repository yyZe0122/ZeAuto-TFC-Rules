package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import local.mcmod.rules.LivestockRules;
import net.dries007.tfc.common.blockentities.InventoryBlockEntity;
import net.dries007.tfc.common.blockentities.NestBoxBlockEntity;
import net.dries007.tfc.common.entities.livestock.MammalProperties;
import net.dries007.tfc.common.entities.livestock.OviparousAnimal;
import net.dries007.tfc.common.entities.livestock.TFCAnimalProperties;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = TFCAnimalProperties.class, remap = false)
interface AnimalFamiliarityMixin {
    @ModifyArg(method = "setBabyTraits", at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/common/entities/livestock/TFCAnimalProperties;setFamiliarity(F)V"), index = 0)
    private float mcmod$babyFamiliarity(float original) {
        return LivestockRules.inherited(((TFCAnimalProperties)this).getFamiliarity(), original);
    }
}

@Mixin(value = MammalProperties.class, remap = false)
interface MammalFamiliarityMixin {
    @ModifyArg(method = "birthChildren", at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/common/entities/livestock/MammalProperties;setFamiliarity(F)V"), index = 0)
    private float mcmod$newbornFamiliarity(float original) {
        return LivestockRules.inherited(((MammalProperties)this).getFamiliarity(), original);
    }
}

@Mixin(value = OviparousAnimal.class, remap = false)
abstract class EggFamiliarityMixin {
    @ModifyArg(method = "makeEgg", at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/common/entities/livestock/OviparousAnimal;setFamiliarity(F)V"), index = 0)
    private float mcmod$chickFamiliarity(float original) {
        return LivestockRules.inherited(((OviparousAnimal)(Object)this).getFamiliarity(), original);
    }
}

@Mixin(value = NestBoxBlockEntity.class, remap = false)
abstract class NestGuanoMixin {
    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/util/Helpers;insertOne(Lnet/dries007/tfc/common/blockentities/InventoryBlockEntity;Lnet/minecraft/world/item/ItemStack;)Z"))
    private static boolean mcmod$nestedEgg(InventoryBlockEntity<?> nest, ItemStack egg, Operation<Boolean> original, @Local OviparousAnimal bird) {
        boolean inserted = original.call(nest,egg);
        if (inserted && egg.is(Items.EGG)) LivestockRules.laidEgg(bird);
        return inserted;
    }

    @WrapOperation(method = "serverTick", at = @At(value = "INVOKE", target = "Lnet/dries007/tfc/util/Helpers;spawnItem(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/item/ItemStack;D)Z"))
    private static boolean mcmod$droppedEgg(Level level, BlockPos pos, ItemStack egg, double offset, Operation<Boolean> original, @Local OviparousAnimal bird) {
        boolean spawned = original.call(level,pos,egg,offset);
        if (spawned && egg.is(Items.EGG)) LivestockRules.laidEgg(bird);
        return spawned;
    }
}
