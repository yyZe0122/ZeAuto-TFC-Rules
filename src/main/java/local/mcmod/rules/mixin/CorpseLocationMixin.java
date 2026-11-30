package local.mcmod.rules.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import de.maxhenkel.corpse.Main;
import de.maxhenkel.corpse.corelib.death.PlayerDeathEvent;
import de.maxhenkel.corpse.events.DeathEvents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = DeathEvents.class, remap = false)
abstract class CorpseLocationMixin {
    @WrapOperation(method = "playerDeath", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean mcmod$sendRecoveryLocation(ServerLevel world, Entity corpse, Operation<Boolean> spawn, PlayerDeathEvent event) {
        boolean spawned = spawn.call(world, corpse);
        if (spawned) {
            var pos = corpse.blockPosition();
            var coords = pos.getX() + " " + pos.getY() + " " + pos.getZ();
            var dimension = world.dimension().location();
            var name = Component.translatableWithFallback(dimension.toLanguageKey("dimension"), dimension.toString());
            var message = Component.translatable("mc_mod_rules.recovery.location", name, coords);
            long lifetime = Main.SERVER_CONFIG.corpseForceDespawnTime.get() * 50L;
            if (lifetime > 0) {
                long millis = lifetime - (System.currentTimeMillis() - event.getDeath().getTimestamp());
                message.append(Component.translatable("mc_mod_rules.recovery.minutes", Math.max(0, (millis + 59999) / 60000)));
            }
            event.getPlayer().sendSystemMessage(message.withStyle(style -> style.withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, coords))));
        }
        return spawned;
    }
}
