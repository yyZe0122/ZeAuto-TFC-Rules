package local.mcmod.rules.client;

import local.mcmod.rules.StoneLauncherItem;
import local.mcmod.rules.StoneWeapons;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = "mc_mod_rules", value = Dist.CLIENT)
public final class StoneWeaponsClient {
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(StoneWeapons.STONE_PROJECTILE.get(), ThrownItemRenderer::new);
    }

    @SubscribeEvent
    public static void addTooltip(ItemTooltipEvent event) {
        if (event.getItemStack().getItem() instanceof StoneLauncherItem launcher) {
            event.getToolTip().add(Component.translatable("mc_mod_rules.stone_launcher.damage",
                CombatScale.formatAmount(launcher.impactDamage())).withStyle(ChatFormatting.GRAY));
            event.getToolTip().add(Component.translatable("mc_mod_rules.stone_launcher.charge").withStyle(ChatFormatting.GRAY));
        }
    }
}
