package local.mcmod.rules.mixin;

import com.eerussianguy.firmalife.common.FLForgeEvents;
import com.eerussianguy.firmalife.common.blockentities.OvenBottomBlockEntity;
import com.eerussianguy.firmalife.common.blocks.oven.OvenBottomBlock;
import net.dries007.tfc.util.events.StartFireEvent;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FLForgeEvents.class, remap = false)
abstract class OvenFireStartMixin {
    @Inject(method = "onFireStart(Lnet/dries007/tfc/util/events/StartFireEvent;)V",
        at = @At("HEAD"), cancellable = true, require = 1)
    private static void mcmod$checkOvenIgnition(StartFireEvent event, CallbackInfo ci) {
        var before = event.getState();
        if (!(before.getBlock() instanceof OvenBottomBlock)) return;
        ci.cancel();

        var level = event.getLevel();
        var pos = event.getPos();
        if (level.isClientSide() || before.getValue(BlockStateProperties.LIT)
            || !(level.getBlockEntity(pos) instanceof OvenBottomBlockEntity oven) || !oven.light(before)) return;

        var after = level.getBlockState(pos);
        if (after.is(before.getBlock()) && after.getValue(BlockStateProperties.LIT)) event.setCanceled(true);
    }
}
