package local.mcmod.rules.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import local.mcmod.rules.AncientArrays;
import local.mcmod.rules.ArraySignal;
import net.blay09.mods.waystones.block.entity.WaystoneBlockEntity;
import net.blay09.mods.waystones.client.render.WaystoneRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = WaystoneRenderer.class, remap = false)
abstract class ArrayRuneGlowMixin {
    @Inject(method = "render(Lnet/blay09/mods/waystones/block/entity/WaystoneBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V", at = @At("HEAD"), cancellable = true)
    private void mcmod$extinguish(WaystoneBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay, CallbackInfo ci) {
        if (AncientArrays.core(be.getBlockState()) && ArraySignal.visible
                .filter(AncientArrays.lower(be.getBlockPos(), be.getBlockState())::equals).isEmpty()) ci.cancel();
    }
}
