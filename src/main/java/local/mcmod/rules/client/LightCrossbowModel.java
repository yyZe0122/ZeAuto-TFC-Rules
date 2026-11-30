package local.mcmod.rules.client;

import java.util.List;
import local.mcmod.rules.SurvivalEquipment;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = "mc_mod_rules", value = Dist.CLIENT)
public final class LightCrossbowModel {
    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (String property : List.of("pull", "pulling", "charged", "firework")) {
                var key = ResourceLocation.withDefaultNamespace(property);
                ItemProperties.register(SurvivalEquipment.LIGHT_CROSSBOW.get(), key,
                    ItemProperties.getProperty(Items.CROSSBOW.getDefaultInstance(), key));
            }
        });
    }
}
