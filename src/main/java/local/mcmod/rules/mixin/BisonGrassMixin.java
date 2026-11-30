package local.mcmod.rules.mixin;

import com.github.alexthe666.alexsmobs.entity.EntityBison;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.dries007.tfc.common.blocks.soil.IGrassBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = EntityBison.class, remap = false)
abstract class BisonGrassMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/world/level/block/Block;)Z"), require = 2)
    private boolean mcmod$edibleGrass(BlockState state, Block block, Operation<Boolean> original) {
        return original.call(state,block) || block == Blocks.GRASS_BLOCK && state.getBlock() instanceof IGrassBlock;
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean mcmod$grazedSoil(Level level, BlockPos pos, BlockState dirt, int flags, Operation<Boolean> original) {
        if (dirt.is(Blocks.DIRT) && level.getBlockState(pos).getBlock() instanceof IGrassBlock grass) dirt = grass.getDirt();
        return original.call(level,pos,dirt,flags);
    }
}
