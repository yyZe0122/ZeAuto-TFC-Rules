package local.mcmod.rules.client;

import local.mcmod.rules.MetalFoodVesselBlock;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.item.ItemPropertyFunction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = MetalFoodVesselBlock.MOD_ID, value = Dist.CLIENT)
public final class MetalFoodVesselClient {
    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(MetalFoodVesselBlock.MENU.get(), MetalFoodVesselScreen::new);
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            var predicate = ResourceLocation.fromNamespaceAndPath(MetalFoodVesselBlock.MOD_ID, "sealed");
            registerSealed(MetalFoodVesselBlock.WROUGHT_IRON.get(), predicate);
            registerSealed(MetalFoodVesselBlock.STEEL.get(), predicate);
        });
    }

    private static void registerSealed(MetalFoodVesselBlock vessel, ResourceLocation predicate) {
        ItemPropertyFunction sealed = (stack, level, entity, seed) -> vessel.isStackSealed(stack) ? 1.0F : 0.0F;
        ItemProperties.register(vessel.asItem(), predicate, sealed);
    }
}
