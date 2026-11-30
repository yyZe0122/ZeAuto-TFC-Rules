package local.mcmod.rules.mixin;

import com.mojang.datafixers.util.Either;
import local.mcmod.rules.AncientArrays;
import net.blay09.mods.waystones.api.TeleportDestination;
import net.blay09.mods.waystones.api.Waystone;
import net.blay09.mods.waystones.api.WaystoneOrigin;
import net.blay09.mods.waystones.api.WaystoneTeleportContext;
import net.blay09.mods.waystones.api.error.WaystoneTeleportError;
import net.blay09.mods.waystones.core.WaystoneTeleportManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.Optional;

@Mixin(value = WaystoneTeleportManager.class, remap = false)
abstract class ArrayTravelMixin {
    @Inject(method = "validateTeleportStart", at = @At("HEAD"), cancellable = true)
    private static void mcmod$checkDeparture(WaystoneTeleportContext context, CallbackInfoReturnable<Either<Void, WaystoneTeleportError>> cir) {
        AncientArrays.checkTrip(context, false).ifPresent(error -> cir.setReturnValue(Either.right(error)));
    }

    // The selection menu loads the destination chunk asynchronously. Both
    // stations and their shared unlocks are checked again before movement.
    @Inject(method = "validatePendingTeleport", at = @At("HEAD"), cancellable = true)
    private static void mcmod$checkArrival(WaystoneTeleportContext context, Level sourceLevel, MinecraftServer server,
            CallbackInfoReturnable<Either<Void, WaystoneTeleportError>> cir) {
        AncientArrays.checkTrip(context, true).ifPresent(error -> cir.setReturnValue(Either.right(error)));
    }

    @Inject(method = "resolveDefaultDestination", at = @At("HEAD"), cancellable = true)
    private static void mcmod$findStandingSpace(ServerLevel level, Waystone waystone, CallbackInfoReturnable<Optional<TeleportDestination>> cir) {
        if (waystone.getOrigin() != WaystoneOrigin.WILDERNESS) return;
        if (!AncientArrays.platformReady(level, waystone.getPos())) {
            cir.setReturnValue(Optional.empty());
            return;
        }
        BlockPos base = AncientArrays.lower(waystone.getPos(), level.getBlockState(waystone.getPos()));
        cir.setReturnValue(AncientArrays.intact(level, base) ? AncientArrays.landing(level, base) : Optional.empty());
    }
}
