package local.mcmod.rules;

import net.blay09.mods.balm.api.Balm;
import net.blay09.mods.waystones.api.event.WaystoneTeleportEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.dries007.tfc.common.container.AnvilContainer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;

@Mod("mc_mod_rules")
public final class PackRules {
    public PackRules(IEventBus modBus) {
        PackCraftingRecipes.register(modBus);
        PackArmory.register(modBus);
        StoneWeapons.register(modBus);
        SurvivalEquipment.register(modBus);
        OreGeneration.register(modBus);
        modBus.addListener(CreatureResources::forestForage);
        modBus.addListener(CombatEquipment::durability);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, CombatEquipment::attributes);
        NeoForge.EVENT_BUS.addListener(CombatMobs::join);
        NeoForge.EVENT_BUS.addListener(CombatMobs::structureGuard);
        NeoForge.EVENT_BUS.addListener(CombatMobs::encounterTick);
        NeoForge.EVENT_BUS.addListener(CombatMobs::wormLeftLevel);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CombatMobs::encounterDeath);
        NeoForge.EVENT_BUS.addListener(CreatureResources::milk);
        NeoForge.EVENT_BUS.addListener(CreatureHabitats::spawn);
        NeoForge.EVENT_BUS.addListener(CreatureHabitats::pool);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, CombatMobs::damage);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CombatEquipment::armorPenetration);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, SpecialAttackCaps::preDamage);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, SpecialAttackCaps::postDamage);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, CombatMobs::postDamage);
        NeoForge.EVENT_BUS.addListener(SpecialAttackCaps::castLeftLevel);
        NeoForge.EVENT_BUS.addListener(SpecialAttackCaps::playerLogout);
        NeoForge.EVENT_BUS.addListener(SpecialAttackCaps::serverStop);
        NeoForge.EVENT_BUS.addListener(CombatEquipment::clearReplacedSoulbaneOwner);
        NeoForge.EVENT_BUS.addListener(CombatMobs::assist);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CombatMobs::shield);
        ChaosRewards.TYPES.register(modBus);
        ChaosSites.register();
        Garrisons.register();
        NeoForge.EVENT_BUS.addListener(EncounterCalendar::start);
        NeoForge.EVENT_BUS.addListener(NaturalEnemies::publish);
        NeoForge.EVENT_BUS.addListener(NaturalEnemies::unload);
        IndustrialMaterials.register(modBus);
        MetalFoodVesselBlock.register(modBus);
        modBus.addListener(QuarryDrill::register);
        NeoForge.EVENT_BUS.addListener(QuarrySupports::tick);
        AncientArrays.ATTACHMENTS.register(modBus);
        Balm.getEvents().onEvent(WaystoneTeleportEvent.Prepare.class, AncientArrays::prepareDestination);
        modBus.addListener(ArraySignal::register);
        modBus.addListener(ChunkMarks::register);
        modBus.addListener(ChunkMarkPackets::register);
        modBus.addListener(PublicWaypointPackets::register);
        modBus.addListener(AnvilStepPacket::register);
        NeoForge.EVENT_BUS.addListener(ChunkMarks::login);
        NeoForge.EVENT_BUS.addListener(ChunkMarks::logout);
        NeoForge.EVENT_BUS.addListener(ChunkMarks::tick);
        NeoForge.EVENT_BUS.addListener(ChunkMarks::stop);
        NeoForge.EVENT_BUS.addListener(PublicWaypoints::login);
        NeoForge.EVENT_BUS.addListener(BeeAdvancements::pickup);
        NeoForge.EVENT_BUS.addListener(ArraySignal::update);
        NeoForge.EVENT_BUS.addListener(ArrayCoreProtection::breakSpeed);
        NeoForge.EVENT_BUS.addListener(PackRules::tooltip);
        NeoForge.EVENT_BUS.addListener(PackRules::closeAnvil);
    }

    private static void closeAnvil(PlayerContainerEvent.Close event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getContainer() instanceof AnvilContainer menu)) return;
        ((AnvilJob) menu.getBlockEntity()).mcmod$closed(player);
    }

    private static void tooltip(ItemTooltipEvent event) {
        if (NestingRules.blocksStorageInsertion(event.getItemStack())) {
            String hint = NestingRules.isOreVessel(event.getItemStack()) ? "mc_mod_rules.ore_vessel"
                : event.getItemStack().is(net.dries007.tfc.common.TFCTags.Items.FIRED_VESSELS)
                ? "mc_mod_rules.mixed_vessel" : "mc_mod_rules.no_nesting";
            event.getToolTip().add(Component.translatable(hint)
                .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
