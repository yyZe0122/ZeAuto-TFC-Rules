package local.mcmod.rules.mixin;

import net.dries007.tfc.config.ItemTemperatureDisplayStyle;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ItemTemperatureDisplayStyle.class, remap = false)
abstract class ItemHeatDisplayMixin {
    // Both field guides explicitly request Celsius when the configured item style is COLOR.
    @Inject(method = "format", at = @At("HEAD"), cancellable = true)
    private void mcmod$formatHeat(float temperature, CallbackInfoReturnable<MutableComponent> result) {
        result.setReturnValue(ItemTemperatureDisplayStyle.COLOR.formatColored(temperature));
    }

    @Inject(method = "formatColored", at = @At("HEAD"), cancellable = true)
    private void mcmod$useHeatColors(float temperature, CallbackInfoReturnable<MutableComponent> result) {
        if ((Object) this != ItemTemperatureDisplayStyle.COLOR) {
            result.setReturnValue(ItemTemperatureDisplayStyle.COLOR.formatColored(temperature));
        }
    }

    // Device thermometers request a label even when the attached device has no heat.
    @Inject(method = "formatRange", at = @At("HEAD"), cancellable = true)
    private void mcmod$formatDeviceHeat(float temperature, CallbackInfoReturnable<MutableComponent> result) {
        MutableComponent heat = ItemTemperatureDisplayStyle.COLOR.formatColored(temperature);
        result.setReturnValue(heat != null ? heat : Component.translatable("mc_mod_rules.heat.unheated").withStyle(ChatFormatting.GRAY));
    }
}
