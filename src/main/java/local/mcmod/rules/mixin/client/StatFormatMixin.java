package local.mcmod.rules.mixin.client;

import local.mcmod.rules.client.CombatScale;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.stats.Stat;
import net.minecraft.stats.StatType;
import net.minecraft.stats.Stats;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Stat.class)
abstract class StatFormatMixin {
    @Shadow public abstract StatType<?> getType();
    @Shadow public abstract Object getValue();

    @Inject(method = "format(I)Ljava/lang/String;", at = @At("HEAD"), cancellable = true)
    private void mcmod$formatDamage(int value, CallbackInfoReturnable<String> cir) {
        if (getType() != Stats.CUSTOM || !(getValue() instanceof ResourceLocation id)
            || !"minecraft".equals(id.getNamespace())) return;

        switch (id.getPath()) {
            case "damage_dealt", "damage_dealt_absorbed", "damage_dealt_resisted", "damage_taken",
                "damage_blocked_by_shield", "damage_absorbed", "damage_resisted" -> {
                if (CombatScale.scale() == 50) cir.setReturnValue(CombatScale.formatInteger(5L * value));
            }
        }
    }
}
