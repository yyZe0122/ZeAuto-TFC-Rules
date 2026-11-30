package local.mcmod.rules.mixin;

import com.eerussianguy.firmalife.common.blockentities.FLBeehiveBlockEntity;
import com.eerussianguy.firmalife.common.blockentities.WoodenBeehiveBlockEntity;
import com.eerussianguy.firmalife.common.capabilities.bee.BeeComponent;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = FLBeehiveBlockEntity.class, remap = false)
abstract class WoodenHiveHoneyMixin {
    @Unique private static final int MCMOD_PEAK_FLOWERS = 30;

    // TAIL is the productive return, after the low-flower and parasite checks.
    @ModifyReturnValue(method = "getHoneyTickChanceInverted", at = @At("TAIL"), require = 1, allow = 1)
    private int mcmod$scaleHoneyChance(int peakInterval, BeeComponent bee, int flowers) {
        if ((Object) this instanceof WoodenBeehiveBlockEntity && flowers < MCMOD_PEAK_FLOWERS) {
            // Round up so that even 29 flowers is below the queen's full daily chance.
            return Math.ceilDiv(peakInterval * MCMOD_PEAK_FLOWERS, flowers);
        }
        return peakInterval;
    }
}
