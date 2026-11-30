package local.mcmod.rules.mixin;

import net.dries007.tfc.common.items.TFCItems;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.level.ItemLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Sheep.class)
abstract class SheepWoolMixin {
    @ModifyArg(method = "shear", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/world/entity/animal/Sheep;spawnAtLocation(Lnet/minecraft/world/level/ItemLike;I)Lnet/minecraft/world/entity/item/ItemEntity;"), index = 0)
    private ItemLike mcmod$fleece(ItemLike wool) { return TFCItems.WOOL.get(); }
}
