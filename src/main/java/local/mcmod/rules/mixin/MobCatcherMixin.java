package local.mcmod.rules.mixin;

import java.util.Optional;
import local.mcmod.rules.NestingRules;
import net.dries007.tfc.common.TFCTags;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.p3pp3rf1y.sophisticatedbackpacks.upgrades.mobcatcher.MobCatcherHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MobCatcherHandler.class, remap = false)
abstract class MobCatcherMixin {
    // The native player, blocklist, passenger and ownership checks precede the inventory check.
    @Inject(method = "getEligibilityError(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/entity/LivingEntity;Z)Ljava/util/Optional;",
        at = @At(value = "FIELD", target = "Lnet/p3pp3rf1y/sophisticatedbackpacks/upgrades/mobcatcher/MobCatcherUpgradeConfig;"
            + "disallowInventoryEntities:Lnet/neoforged/neoforge/common/ModConfigSpec$BooleanValue;"), cancellable = true)
    private static void mcmod$checkAnimal(ServerPlayer player, LivingEntity target, boolean advanced,
            CallbackInfoReturnable<Optional<Component>> cir) {
        var type = target.getType();
        if (!EntityType.getKey(type).getNamespace().equals("tfc")
                || !(type.is(TFCTags.Entities.FARM_ANIMALS) || type.is(TFCTags.Entities.PETS))) {
            cir.setReturnValue(Optional.of(Component.translatable("mc_mod_rules.mob_catcher.livestock_only")));
        } else if (NestingRules.hasAnimalCargo(target)) {
            cir.setReturnValue(Optional.of(Component.translatable("mc_mod_rules.mob_catcher.unload")));
        }
    }

    // The native cost averages effective max health with min(current, max), then applies its multiplier and rounds up.
    @Redirect(method = "getSlotCost(Lnet/minecraft/world/entity/LivingEntity;Z)I",
        at = @At(value = "INVOKE", target = "Ljava/lang/Math;min(DD)D"))
    private static double mcmod$chargeFullHealth(double currentHealth, double effectiveMaxHealth) {
        return effectiveMaxHealth;
    }
}
