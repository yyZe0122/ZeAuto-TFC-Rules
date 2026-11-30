package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import local.mcmod.rules.ChaosSites;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.util.InteractionManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = InteractionManager.class, remap = false)
abstract class SnowPlacementMixin {
    // TFC handles the snow item before NeoForge begins capturing ordinary block placements.
    @WrapOperation(method = "onItemUseWith", at = @At(value = "INVOKE", target =
        "Lnet/dries007/tfc/util/InteractionManager$OnItemUseAction;onItemUse(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;"),
        require = 1, allow = 1)
    private static InteractionResult mcmod$recordPlayerSnow(InteractionManager.OnItemUseAction action,
            ItemStack stack, UseOnContext context, Operation<InteractionResult> original) {
        if (!stack.is(Items.SNOW) || !(context.getLevel() instanceof ServerLevel level) || context.getPlayer() == null)
            return original.call(action, stack, context);
        var pos = new BlockPlaceContext(context).getClickedPos();
        var before = level.getBlockState(pos);
        var result = original.call(action, stack, context);
        var placed = level.getBlockState(pos);
        if (result.consumesAction() && placed != before && (placed.is(Blocks.SNOW) || placed.is(TFCBlocks.SNOW_PILE.get())))
            ChaosSites.committedEdit(level, pos, before);
        return result;
    }
}
