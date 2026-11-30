package local.mcmod.rules.mixin;

import com.simibubi.create.infrastructure.ponder.scenes.fluid.PipeScenes;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = PipeScenes.class, remap = false)
abstract class PipePonderMixin {
    @ModifyArg(method = "interaction", at = @At(value = "INVOKE", target =
        "Lcom/simibubi/create/foundation/ponder/CreateSceneBuilder$WorldInstructions;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)V"), index = 1)
    private static BlockState mcmod$showDrainableContainer(BlockState state) {
        if (!state.is(Blocks.BEE_NEST)) return state;
        return state.getValue(BeehiveBlock.HONEY_LEVEL) > 0
            ? Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, LayeredCauldronBlock.MAX_FILL_LEVEL)
            : Blocks.CAULDRON.defaultBlockState();
    }
}
