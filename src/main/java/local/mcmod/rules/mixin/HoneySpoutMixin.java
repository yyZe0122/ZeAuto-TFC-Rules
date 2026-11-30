package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.content.fluids.spout.SpoutBlockEntity;
import com.simibubi.create.foundation.advancement.AllAdvancements;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SpoutBlockEntity.class, remap = false)
abstract class HoneySpoutMixin {
    @Inject(method = "addBehaviours", at = @At("RETURN"))
    private void mcmod$trackHoney(List<BlockEntityBehaviour> behaviours, CallbackInfo ci) {
        ((SpoutBlockEntity) (Object) this).registerAwardables(behaviours, AllAdvancements.HONEY_DRAIN);
    }

    @ModifyExpressionValue(method = "whenItemHeld", at = @At(value = "INVOKE",
        target = "Lcom/simibubi/create/content/fluids/spout/FillingBySpout;fillItem(Lnet/minecraft/world/level/Level;ILnet/minecraft/world/item/ItemStack;Lnet/neoforged/neoforge/fluids/FluidStack;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack mcmod$bottledHoney(ItemStack filled) {
        var spout = (SpoutBlockEntity) (Object) this;
        if (filled.is(Items.HONEY_BOTTLE) && !spout.getLevel().isClientSide) spout.award(AllAdvancements.HONEY_DRAIN);
        return filled;
    }
}
