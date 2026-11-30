package local.mcmod.rules.mixin;

import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemEntity.class)
public interface FanItemPickupAccessor {
    @Accessor("pickupDelay") int mcmod$pickupDelay();
}
