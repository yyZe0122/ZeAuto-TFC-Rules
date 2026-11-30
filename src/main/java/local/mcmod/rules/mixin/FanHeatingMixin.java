package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour.TransportedResult;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessing;
import com.simibubi.create.content.kinetics.fan.processing.FanProcessingType;
import java.util.ArrayList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = FanProcessing.class, priority = 1100, remap = false)
abstract class FanHeatingMixin {
    @Dynamic("WoodenCog merges this heat-recipe helper into Create's FanProcessing at priority 1000")
    @WrapOperation(method = "applyTFCHeatingRecipe(Lnet/minecraft/world/item/ItemStack;Lnet/dries007/tfc/common/component/heat/IHeat;)Lnet/minecraft/world/item/ItemStack;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;setCount(I)V"))
    private static void mcmod$recipeYield(ItemStack product, int inputs, Operation<Void> original) {
        original.call(product,Math.multiplyExact(product.getCount(),inputs));
    }

    @WrapMethod(method = "applyProcessing(Lnet/minecraft/world/entity/item/ItemEntity;Lcom/simibubi/create/content/kinetics/fan/processing/FanProcessingType;)Z")
    private static boolean mcmod$looseStacks(ItemEntity entity, FanProcessingType fan, Operation<Boolean> original) {
        boolean changed = original.call(entity,fan);
        if (!changed || entity.isRemoved() || !(entity.level() instanceof ServerLevel level)) return changed;
        var result = entity.getItem();
        int limit = result.getMaxStackSize();
        if (result.getCount() <= limit) return changed;
        var remaining = result.copy();
        entity.setItem(remaining.split(limit));
        var owner = entity.getOwner();
        while (!remaining.isEmpty()) {
            var extra = entity.copy();
            extra.setItem(remaining.split(limit));
            extra.setDeltaMovement(entity.getDeltaMovement());
            extra.setTarget(entity.getTarget());
            extra.setPickUpDelay(((FanItemPickupAccessor)entity).mcmod$pickupDelay());
            if (owner != null) extra.setThrower(owner);
            level.addFreshEntity(extra);
        }
        return changed;
    }

    @WrapMethod(method = "applyProcessing(Lcom/simibubi/create/content/kinetics/belt/transport/TransportedItemStack;Lnet/minecraft/world/level/Level;Lcom/simibubi/create/content/kinetics/fan/processing/FanProcessingType;)Lcom/simibubi/create/content/kinetics/belt/behaviour/TransportedItemStackHandlerBehaviour$TransportedResult;")
    private static TransportedResult mcmod$beltStacks(TransportedItemStack input, Level level, FanProcessingType fan, Operation<TransportedResult> original) {
        var result = original.call(input,level,fan);
        if (result.doesNothing() || result.hasHeldOutput() || result.getOutputs().size() != 1) return result;
        var first = result.getOutputs().getFirst();
        var remaining = first.stack;
        int limit = remaining.getMaxStackSize();
        if (remaining.getCount() <= limit) return result;
        var outputs = new ArrayList<TransportedItemStack>();
        first.stack = remaining.split(limit);
        outputs.add(first);
        while (!remaining.isEmpty()) {
            var extra = first.copy();
            extra.stack = remaining.split(limit);
            outputs.add(extra);
        }
        return TransportedResult.convertTo(outputs);
    }
}
