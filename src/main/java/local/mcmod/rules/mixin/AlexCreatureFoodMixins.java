package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import local.mcmod.rules.CreatureResources;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "com.github.alexthe666.alexsmobs.entity.EntityOrca", remap = false)
abstract class OrcaFoodMixin {
    @ModifyReturnValue(method = "isFood", at = @At("RETURN"))
    private boolean mcmod$salmon(boolean valid, ItemStack stack) {
        return valid || stack.is(CreatureResources.item("tfc:food/salmon"));
    }
}

@Mixin(targets = "com.github.alexthe666.alexsmobs.entity.ai.BunfungusAIBeg", remap = false)
abstract class BunfungusFoodMixin {
    @ModifyReturnValue(method = "isFood", at = @At("RETURN"))
    private boolean mcmod$carrot(boolean valid, ItemStack stack) {
        return valid || stack.is(CreatureResources.item("tfc:food/carrot"));
    }
}

@Mixin(targets = "com.github.alexthe666.alexsmobs.entity.EntityTiger", remap = false)
abstract class TigerFoodMixin {
    @ModifyExpressionValue(method = "getChanceForEffect", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/item/ItemStack;getItem()Lnet/minecraft/world/item/Item;"))
    private Item mcmod$meat(Item food) {
        var id = BuiltInRegistries.ITEM.getKey(food);
        if (!id.getNamespace().equals("tfc")) return food;
        return switch (id.getPath()) {
            case "food/pork" -> Items.PORKCHOP;
            case "food/cooked_pork" -> Items.COOKED_PORKCHOP;
            case "food/chicken" -> Items.CHICKEN;
            case "food/cooked_chicken" -> Items.COOKED_CHICKEN;
            default -> food;
        };
    }
}

@Mixin(targets = "com.github.alexthe666.alexsmobs.entity.ai.GrizzlyBearAIBeehive", remap = false)
abstract class GrizzlyHoneyMixin {
    @ModifyExpressionValue(method = "eatHive", at = @At(value = "FIELD", target = "Lnet/minecraft/world/item/Items;HONEYCOMB:Lnet/minecraft/world/item/Item;"))
    private Item mcmod$honey(Item source) { return CreatureResources.item("firmalife:food/raw_honey"); }
}
