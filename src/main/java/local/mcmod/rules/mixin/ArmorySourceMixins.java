package local.mcmod.rules.mixin;

import com.nukateam.cgs.common.handlers.GuanoAccumulationHandler;
import net.neoforged.neoforge.event.LootTableLoadEvent;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.xiyu.spartanweaponryunofficial.event.CommonEventHandler;
import org.xiyu.spartanweaponryunofficial.init.ModOilRecipes;

@Mixin(value = CommonEventHandler.class, remap = false)
abstract class SpartanAcquisitionMixin {
    @Inject(method = "onLootTableLoad", at = @At("HEAD"), cancellable = true)
    private static void mcmod$noArmoryLoot(LootTableLoadEvent event, CallbackInfo ci) { ci.cancel(); }

    @Inject(method = "addVillagerTrades", at = @At("HEAD"), cancellable = true)
    private static void mcmod$noArmoryTrades(VillagerTradesEvent event, CallbackInfo ci) { ci.cancel(); }
}

@Mixin(value = ModOilRecipes.class, remap = false)
abstract class SpartanOilMixin {
    @Inject(method = "initOilRecipes", at = @At("HEAD"), cancellable = true)
    private static void mcmod$noOilBrewing(RegisterBrewingRecipesEvent event, CallbackInfo ci) { ci.cancel(); }
}

@Mixin(value = GuanoAccumulationHandler.class, remap = false)
abstract class CgsGuanoMixin {
    @Inject(method = "onBatUpdate", at = @At("HEAD"), cancellable = true)
    private static void mcmod$noCgsGuano(EntityTickEvent.Pre event, CallbackInfo ci) { ci.cancel(); }
}
