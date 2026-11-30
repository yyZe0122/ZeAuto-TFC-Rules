package local.mcmod.rules.mixin;

import java.util.UUID;
import net.blay09.mods.waystones.block.entity.WaystoneBlockEntityBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = WaystoneBlockEntityBase.class, remap = false)
public interface WaystoneBlockEntityAccessor {
    @Accessor("waystoneUid") UUID mcmod$waystoneUid();
}
