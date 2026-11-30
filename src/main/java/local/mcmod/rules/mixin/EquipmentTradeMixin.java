package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import local.mcmod.rules.SurvivalEquipment;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.trading.MerchantOffers;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractVillager.class)
abstract class EquipmentTradeMixin {
    @Shadow protected MerchantOffers offers;

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void mcmod$structureOffers(CompoundTag tag, CallbackInfo ci) {
        if (offers == null) return;
        var iterator = offers.listIterator();
        while (iterator.hasNext()) {
            var before = iterator.next();
            var after = SurvivalEquipment.trade(before);
            if (after == null) iterator.remove();
            else if (after != before) iterator.set(after);
        }
    }

    @ModifyExpressionValue(method = "addOffersFromItemListings", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/npc/VillagerTrades$ItemListing;getOffer(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/util/RandomSource;)Lnet/minecraft/world/item/trading/MerchantOffer;"))
    private MerchantOffer mcmod$survivalOffer(MerchantOffer offer) {
        return offer == null ? null : SurvivalEquipment.trade(offer);
    }
}
