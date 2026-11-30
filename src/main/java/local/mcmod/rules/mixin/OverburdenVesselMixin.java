package local.mcmod.rules.mixin;

import local.mcmod.rules.VesselPreservation;
import net.dries007.tfc.ForgeEventHandler;
import net.dries007.tfc.common.effect.TFCEffects;
import net.dries007.tfc.util.Helpers;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ForgeEventHandler.class, remap = false)
abstract class OverburdenVesselMixin {
    @Inject(method = "onPlayerTick(Lnet/neoforged/neoforge/event/tick/PlayerTickEvent$Pre;)V",
        at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Lnet/dries007/tfc/config/ServerConfig;enableOverburdening:Ljava/util/function/Supplier;"),
        cancellable = true, require = 1, allow = 1)
    private static void mcmod$loadedVessel(PlayerTickEvent.Pre event, CallbackInfo ci) {
        // This point is after the rain, client and invulnerability checks and before the 20-tick carry check.
        var player = event.getEntity();
        if (!VesselPreservation.carriesFoodVessel(player)) return;
        if (!player.hasEffect(TFCEffects.OVERBURDENED.holder()) || player.level().getGameTime() % 20L == 0) {
            player.addEffect(Helpers.getOverburdened(false));
        }
        ci.cancel();
    }
}
