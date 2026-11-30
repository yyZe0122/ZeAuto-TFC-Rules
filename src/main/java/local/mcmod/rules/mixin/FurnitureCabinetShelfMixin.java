package local.mcmod.rules.mixin;

import com.likegg.tff.blocks.entity.WallCabinetWithShelfBlockEntity;
import local.mcmod.rules.NestingRules;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = WallCabinetWithShelfBlockEntity.class, remap = false)
abstract class FurnitureCabinetShelfMixin {
    @Inject(method = "interactWithShelf", at = @At("HEAD"), cancellable = true)
    private void mcmod$insert(Player player, ItemStack held, CallbackInfoReturnable<Boolean> cir) {
        if (NestingRules.blocksStorageInsertion(held)) cir.setReturnValue(false);
    }
}
