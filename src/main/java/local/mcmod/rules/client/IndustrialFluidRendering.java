package local.mcmod.rules.client;

import local.mcmod.rules.IndustrialMaterials;
import net.dries007.tfc.client.ClientEventHandler;
import net.dries007.tfc.client.extensions.FluidRendererExtension;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.model.DynamicFluidContainerModel;
import net.neoforged.neoforge.fluids.FluidType;

@EventBusSubscriber(modid = "mc_mod_rules", value = Dist.CLIENT)
public final class IndustrialFluidRendering {
    @SubscribeEvent
    public static void fluids(RegisterClientExtensionsEvent event) {
        metal(event, IndustrialMaterials.INDUSTRIAL, 0xffc99c73);
        metal(event, IndustrialMaterials.TUNGSTEN, 0xffa7b3be);
        metal(event, IndustrialMaterials.CHROMATIC, 0xffba88e2);
        oil(event, IndustrialMaterials.FURNACE_COAL_TAR.getType(), 0xff392820);
        oil(event, IndustrialMaterials.SHALE_FUEL_OIL.getType(), 0xff50351d);
    }

    @SubscribeEvent
    public static void buckets(RegisterColorHandlersEvent.Item event) {
        event.register(new DynamicFluidContainerModel.Colors(), IndustrialMaterials.INDUSTRIAL.liquid.getSource().getBucket(),
            IndustrialMaterials.TUNGSTEN.liquid.getSource().getBucket(), IndustrialMaterials.CHROMATIC.liquid.getSource().getBucket());
    }

    private static void metal(RegisterClientExtensionsEvent event, IndustrialMaterials.Metal metal, int color) {
        event.registerFluidType(new FluidRendererExtension(color, ClientEventHandler.MOLTEN_STILL,
            ClientEventHandler.MOLTEN_FLOW, null, null), metal.liquid.getType());
    }

    private static void oil(RegisterClientExtensionsEvent event, FluidType type, int color) {
        event.registerFluidType(new FluidRendererExtension(color, ClientEventHandler.WATER_STILL,
            ClientEventHandler.WATER_FLOW, null, null), type);
    }
}
