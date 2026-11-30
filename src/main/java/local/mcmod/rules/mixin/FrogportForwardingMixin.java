package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import local.mcmod.rules.FrogportForwardingBuffer;
import local.mcmod.rules.NestingRules;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = PackagerBlockEntity.class, remap = false)
abstract class FrogportForwardingMixin {
    @WrapOperation(method = "attemptToSend", at = @At(value = "NEW", target = "(I)Lnet/neoforged/neoforge/items/ItemStackHandler;"),
        require = 1, allow = 1)
    private ItemStackHandler mcmod$forwardFromFrogport(int slots, Operation<ItemStackHandler> original,
            @Local(ordinal = 0) IItemHandler source) {
        if (NestingRules.isFrogportInventory(source)) return new FrogportForwardingBuffer(slots);
        return original.call(slots);
    }
}
