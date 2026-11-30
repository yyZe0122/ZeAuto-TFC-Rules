package local.mcmod.rules.mixin;

import com.github.alexthe666.alexsmobs.entity.EntitySharkToothArrow;
import com.github.alexthe666.alexsmobs.item.AMItemRegistry;
import com.github.alexthe666.alexsmobs.item.ItemModArrow;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = ItemModArrow.class, remap = false)
abstract class SharkToothArrowMixin extends ArrowItem {
    protected SharkToothArrowMixin(Properties properties) {
        super(properties);
    }

    @Override
    public AbstractArrow createArrow(Level level, ItemStack ammo, LivingEntity shooter, @Nullable ItemStack weapon) {
        if (this != AMItemRegistry.SHARK_TOOTH_ARROW.get()) return super.createArrow(level, ammo, shooter, weapon);

        var arrow = new EntitySharkToothArrow(level, shooter);
        var data = (SharkToothArrowAccess) arrow;
        var pickup = ammo.copyWithCount(1);
        data.mcmod$setPickupItemStack(pickup);
        arrow.setCustomName(ammo.get(DataComponents.CUSTOM_NAME));
        if (ammo.remove(DataComponents.INTANGIBLE_PROJECTILE) != null) arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;

        if (weapon != null && level instanceof ServerLevel server) {
            if (weapon.isEmpty()) throw new IllegalArgumentException("Invalid weapon firing an arrow");
            data.mcmod$setFiredFromWeapon(weapon.copy());
            int piercing = EnchantmentHelper.getPiercingCount(server, weapon, pickup);
            if (piercing > 0) data.mcmod$setPierceLevel((byte) piercing);
            EnchantmentHelper.onProjectileSpawned(server, weapon, arrow, ignored -> data.mcmod$setFiredFromWeapon(null));
        }
        return arrow;
    }
}
