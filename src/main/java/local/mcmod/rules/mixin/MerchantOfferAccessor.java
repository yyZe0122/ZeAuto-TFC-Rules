package local.mcmod.rules.mixin;

import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MerchantOffer.class)
public interface MerchantOfferAccessor {
    @Invoker("<init>")
    static MerchantOffer mcmod$offer(ItemCost first, Optional<ItemCost> second, ItemStack result,
            int uses, int maxUses, boolean rewardExperience, int specialPrice, int demand, float multiplier, int xp) {
        throw new AssertionError();
    }
}
