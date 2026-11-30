package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import local.mcmod.rules.PackArmory;
import local.mcmod.rules.SurvivalEquipment;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.xiyu.spartanweaponryunofficial.item.SwordBaseItem;

@Mixin(value = SwordBaseItem.class, remap = false)
abstract class SpartanWeaponMixin extends SwordItem {
    protected SpartanWeaponMixin(Tier tier, Properties properties) { super(tier, properties); }

    @Override public boolean isValidRepairItem(ItemStack stack, ItemStack material) {
        if (PackArmory.chromaticWeapon(stack)) return false;
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id.getNamespace().equals("spartan_weaponry_unofficial") && !SurvivalEquipment.retired(stack)) {
            String metal = switch (id.getPath().split("_", 2)[0]) {
                case "copper" -> "copper";
                case "bronze" -> "bronze";
                case "iron" -> "wrought_iron";
                case "steel" -> "steel";
                default -> null;
            };
            var stock = BuiltInRegistries.ITEM.getKey(material.getItem());
            if (metal != null && stock.equals(ResourceLocation.fromNamespaceAndPath("tfc", "metal/ingot/" + metal))) return true;
        }
        return super.isValidRepairItem(stack, material);
    }

    @Override public boolean isRepairable(ItemStack stack) {
        return !PackArmory.chromaticWeapon(stack) && super.isRepairable(stack);
    }

    @ModifyReturnValue(method = "supportsEnchantment", at = @At("RETURN"))
    private boolean mcmod$weldOnly(boolean supported, ItemStack stack, Holder<Enchantment> enchantment) {
        return supported && !(enchantment.is(Enchantments.MENDING) && PackArmory.chromaticWeapon(stack));
    }

    @ModifyReturnValue(method = "getMaxDamage", at = @At("RETURN"))
    private int mcmod$stackDurability(int original, ItemStack stack) {
        if (SurvivalEquipment.hidden(stack)) return original;
        int maxDamage = stack.getOrDefault(DataComponents.MAX_DAMAGE, original);
        return maxDamage > 0 ? maxDamage : original;
    }
}
