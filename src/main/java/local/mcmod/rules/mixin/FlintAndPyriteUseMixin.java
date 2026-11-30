package local.mcmod.rules.mixin;

import com.eerussianguy.firmalife.common.blocks.oven.OvenBottomBlock;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.blocks.devices.BlastFurnaceBlock;
import net.dries007.tfc.common.blocks.devices.BloomeryBlock;
import net.dries007.tfc.common.blocks.devices.LampBlock;
import net.dries007.tfc.common.items.FlintAndPyriteItem;
import net.dries007.tfc.config.TFCConfig;
import net.dries007.tfc.util.events.StartFireEvent;
import net.dries007.tfc.util.events.StartFireEvent.FireStrength;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FlintAndPyriteItem.class, remap = false)
abstract class FlintAndPyriteUseMixin {
    @Inject(method = "useOn(Lnet/minecraft/world/item/context/UseOnContext;)Lnet/minecraft/world/InteractionResult;",
        at = @At("HEAD"), cancellable = true, require = 1)
    private void mcmod$tryPyriteIgnition(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        cir.setReturnValue(InteractionResult.CONSUME);
        var player = context.getPlayer();
        if (!(context.getLevel() instanceof ServerLevel level) || player == null) return;

        var pos = context.getClickedPos();
        var state = level.getBlockState(pos);
        var block = state.getBlock();
        var stack = context.getItemInHand();
        double chance = TFCConfig.SERVER.flintAndPyriteChance.get();
        boolean unlitFurnace = (block instanceof BloomeryBlock || block instanceof BlastFurnaceBlock)
            && !state.getValue(BlockStateProperties.LIT);
        // Existing devices and charcoal forges still use spark strength. Ground strikes roll only for the new firepit.
        boolean device = state.hasBlockEntity() || state.hasProperty(BlockStateProperties.LIT)
            || state.is(TFCBlocks.CHARCOAL_PILE.get());
        var strength = unlitFurnace || (device && level.random.nextFloat() < chance) ? FireStrength.STRONG : FireStrength.WEAK;
        var firepitChance = level.isRainingAt(pos.above()) ? chance * .3 : chance;
        boolean lit = StartFireEvent.startFire(level, pos, state, context.getClickedFace(), player, stack, strength, firepitChance);
        if (!lit && (block instanceof LampBlock || block instanceof OvenBottomBlock)) {
            cir.setReturnValue(InteractionResult.FAIL);
            return;
        }

        if (!player.isCreative()) stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.getHand()));
        level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1f,
            .8f + level.random.nextFloat() * .4f);
    }
}
