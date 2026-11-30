package local.mcmod.rules.mixin;

import com.bobmowzie.mowziesmobs.server.entity.umvuthana.trade.Trade;
import com.bobmowzie.mowziesmobs.server.entity.umvuthana.trade.TradeStore;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import local.mcmod.rules.CreatureResources;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = TradeStore.class, remap = false)
abstract class TribeTradeMixin {
    @ModifyReturnValue(method = "get", at = @At("RETURN"))
    private Trade mcmod$price(Trade trade) { return CreatureResources.tribe(trade); }
}
