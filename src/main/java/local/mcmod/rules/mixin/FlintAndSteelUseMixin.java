package local.mcmod.rules.mixin;

import com.eerussianguy.firmalife.common.blocks.oven.OvenBottomBlock;
import net.dries007.tfc.common.blocks.devices.LampBlock;
import net.dries007.tfc.util.InteractionManager;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = InteractionManager.class, remap = false)
abstract class FlintAndSteelUseMixin {
    @Inject(method = "lambda$registerDefaultInteractions$22(Lnet/minecraft/world/item/ItemStack;"
        + "Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;",
        at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
            target = "Lnet/minecraft/world/InteractionResult;PASS:Lnet/minecraft/world/InteractionResult;"),
        cancellable = true, require = 1)
    private static void mcmod$stopFailedDeviceUse(ItemStack stack, UseOnContext context,
                                                   CallbackInfoReturnable<InteractionResult> cir) {
        var block = context.getLevel().getBlockState(context.getClickedPos()).getBlock();
        if (block instanceof LampBlock || block instanceof OvenBottomBlock) cir.setReturnValue(InteractionResult.FAIL);
    }
}
