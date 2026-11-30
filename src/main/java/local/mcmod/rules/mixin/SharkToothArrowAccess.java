package local.mcmod.rules.mixin;

import javax.annotation.Nullable;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = AbstractArrow.class, remap = false)
public interface SharkToothArrowAccess {
    @Accessor("firedFromWeapon")
    void mcmod$setFiredFromWeapon(@Nullable ItemStack weapon);

    @Invoker("setPickupItemStack")
    void mcmod$setPickupItemStack(ItemStack ammo);

    @Invoker("setPierceLevel")
    void mcmod$setPierceLevel(byte level);
}
