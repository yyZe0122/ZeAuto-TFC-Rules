package local.mcmod.rules.mixin;

import com.github.ysbbbbbb.kaleidoscopecookery.init.registry.FoodBiteRegistry;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = FoodBiteRegistry.class, remap = false)
abstract class BlazeLambChopMixin {
    @ModifyExpressionValue(method = "init()V", at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
        target = "Lnet/minecraft/world/item/Items;BLAZE_ROD:Lnet/minecraft/world/item/Item;"))
    private static Item mcmod$leaveBone(Item blazeRod) {
        return Items.BONE;
    }
}
