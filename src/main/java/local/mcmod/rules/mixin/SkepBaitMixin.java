package local.mcmod.rules.mixin;

import com.eerussianguy.firmalife.common.blockentities.FLBeehiveBlockEntity;
import com.eerussianguy.firmalife.common.blockentities.SkepBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(value = SkepBlockEntity.class, remap = false)
abstract class SkepBaitMixin {
    @ModifyConstant(method = "hasBait(I)Z", constant = @Constant(intValue = 30), require = 1, allow = 1)
    private int mcmod$baitFlowerThreshold(int original) {
        // Firmalife uses a strict greater-than check for bait.
        return FLBeehiveBlockEntity.MIN_FLOWERS - 1;
    }
}
