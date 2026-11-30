package local.mcmod.rules.mixin;

import com.eerussianguy.firmalife.common.blockentities.LargePlanterBlockEntity;
import com.eerussianguy.firmalife.common.blocks.greenhouse.LargePlanterBlock;
import com.eerussianguy.firmalife.common.util.Plantable;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = LargePlanterBlock.class, remap = false)
abstract class PlanterPerennialMixin {
    @Unique private static final Set<ResourceLocation> mcmod$trueSeeds = Set.of(
        ResourceLocation.parse("firmalife:seeds/red_grape"), ResourceLocation.parse("firmalife:seeds/white_grape"),
        ResourceLocation.parse("tfc:seeds/pumpkin"), ResourceLocation.parse("tfc:seeds/melon"),
        ResourceLocation.parse("tfc:seeds/squash"));

    @Shadow protected abstract int getUseSlot(BlockHitResult hit, BlockPos pos);

    @Unique
    private static boolean mcmod$cuttingPlant(LargePlanterBlockEntity planter, Plantable plant) {
        return planter.resetGrowthTo() > 0 && !plant.seed().isEmpty()
            && !mcmod$trueSeeds.contains(BuiltInRegistries.ITEM.getKey(plant.seed().getItem()));
    }

    @WrapOperation(method = "takeSlot(Lnet/minecraft/world/level/Level;Lcom/eerussianguy/firmalife/common/blockentities/LargePlanterBlockEntity;ILjava/util/function/Consumer;)Lnet/minecraft/world/ItemInteractionResult;",
        at = @At(value = "INVOKE", target = "Lcom/eerussianguy/firmalife/common/util/Plantable;getSeed()Lnet/minecraft/world/item/ItemStack;"),
        require = 1, allow = 1)
    private static ItemStack mcmod$keepPerennialInPlanter(Plantable plant, Operation<ItemStack> original,
            @Local(argsOnly = true) LargePlanterBlockEntity planter) {
        return mcmod$cuttingPlant(planter, plant) ? ItemStack.EMPTY : original.call(plant);
    }

    @Inject(method = "useItemOn(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/ItemInteractionResult;",
        at = @At("HEAD"), cancellable = true)
    private void mcmod$takeCutting(ItemStack shears, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<ItemInteractionResult> cir) {
        if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || !shears.is(Tags.Items.TOOLS_SHEAR)
                || !(level.getBlockEntity(pos) instanceof LargePlanterBlockEntity planter)) return;
        int slot = getUseSlot(hit, pos);
        if (planter.getGrowth(slot) < 1.0F) return;
        Plantable plant = planter.getPlantable(slot);
        if (plant == null || !mcmod$cuttingPlant(planter, plant)) return;

        if (!level.isClientSide()) {
            ItemStack cutting = plant.getSeed();
            cutting.setCount(1);
            planter.setGrowth(slot, planter.resetGrowthTo());
            planter.setYield(slot, 0);
            planter.resetAbsorbed(slot);
            shears.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
            ItemHandlerHelper.giveItemToPlayer(player, cutting);
        }
        cir.setReturnValue(ItemInteractionResult.sidedSuccess(level.isClientSide()));
    }
}
