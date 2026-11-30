package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import local.mcmod.rules.OreGeneration;
import net.dries007.tfc.world.feature.vein.IVein;
import net.dries007.tfc.world.feature.vein.VeinFeature;
import net.minecraft.world.level.WorldGenLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = VeinFeature.class, remap = false)
abstract class OreOriginMixin {
    @WrapOperation(method = "getVeinsAtChunk", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z"))
    private boolean mcmod$oreCenter(List<?> veins, Object entry, Operation<Boolean> add, @Local(argsOnly = true) WorldGenLevel level) {
        return OreGeneration.acceptsCenter((VeinFeature<?, ?>) (Object) this, level, ((IVein) entry).pos()) && add.call(veins, entry);
    }
}
