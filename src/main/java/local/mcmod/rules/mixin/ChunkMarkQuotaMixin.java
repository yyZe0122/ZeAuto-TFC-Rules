package local.mcmod.rules.mixin;

import com.mojang.authlib.GameProfile;
import local.mcmod.rules.ChunkMarks;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
abstract class ChunkMarkQuotaMixin {
    @Inject(method = {"op", "deop"}, at = @At("RETURN"))
    private void mcmod$refreshQuota(GameProfile profile, CallbackInfo ci) {
        ChunkMarks.permissionChanged(((PlayerList) (Object) this).getServer(), profile);
    }

    @Inject(method = "setAllowCommandsForAllPlayers", at = @At("RETURN"))
    private void mcmod$refreshAllQuotas(boolean allow, CallbackInfo ci) {
        ChunkMarks.permissionsChanged(((PlayerList) (Object) this).getServer());
    }
}
