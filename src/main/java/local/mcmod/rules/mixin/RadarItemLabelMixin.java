package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import local.mcmod.rules.client.DropLabel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import xaero.hud.minimap.radar.render.element.RadarRenderer;

@Mixin(value = RadarRenderer.class, remap = false)
abstract class RadarItemLabelMixin {
    @WrapOperation(method = "renderLabel", at = @At(value = "INVOKE",
        target = "Lxaero/common/misc/Misc;getFixedDisplayName(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/network/chat/Component;"))
    private Component mcmod$itemCount(Entity entity, Operation<Component> original) {
        if (entity instanceof ItemEntity drop) return DropLabel.forEntity(drop);
        return original.call(entity);
    }
}
