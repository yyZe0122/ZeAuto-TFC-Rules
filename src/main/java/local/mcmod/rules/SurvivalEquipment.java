package local.mcmod.rules;

import com.google.gson.Gson;
import com.mojang.serialization.MapCodec;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import local.mcmod.rules.mixin.MerchantOfferAccessor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class SurvivalEquipment {
    private record Policy(Map<String, Set<String>> survival_allowed, Map<String, String> retired_vanilla,
                          Set<String> retired_resources, Map<String, String> loot_materials) {}
    private static final Policy POLICY;
    static {
        try (var reader = new InputStreamReader(SurvivalEquipment.class.getResourceAsStream(
                "/mc_mod_rules/equipment.json"), StandardCharsets.UTF_8)) {
            POLICY = new Gson().fromJson(reader, Policy.class);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("mc_mod_rules");
    public static final DeferredItem<CrossbowItem> LIGHT_CROSSBOW = ITEMS.register("wrought_iron_light_crossbow",
        () -> new CrossbowItem(new Item.Properties().durability(326)
                .component(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY)) {
            @Override public boolean isValidRepairItem(ItemStack stack, ItemStack material) {
                return id(material).equals(ResourceLocation.parse("tfc:metal/rod/wrought_iron"));
            }
        });
    private static final List<DeferredItem<Item>> LININGS = List.of("helmet", "chestplate", "leggings", "boots")
        .stream().map(part -> ITEMS.registerSimpleItem("leather_" + part + "_lining")).toList();

    static void register(IEventBus bus) {
        ITEMS.register(bus);
        var modifiers = DeferredRegister.<MapCodec<? extends IGlobalLootModifier>>create(
            NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, "mc_mod_rules");
        modifiers.register("equipment_salvage", () -> EquipmentLoot.CODEC);
        modifiers.register(bus);
        bus.addListener(EventPriority.LOWEST, SurvivalEquipment::creative);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, SurvivalEquipment::shieldBlock);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, SurvivalEquipment::monsterDrops);
        NeoForge.EVENT_BUS.addListener(SurvivalEquipment::shieldTooltip);
    }

    private static ResourceLocation id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem());
    }

    private static boolean retiredModItem(ResourceLocation id) {
        var allowed = POLICY.survival_allowed.get(id.getNamespace());
        return allowed != null && !allowed.contains(id.toString());
    }

    public static boolean retired(ItemStack stack) {
        var id = id(stack);
        return retiredModItem(id) || POLICY.retired_vanilla.containsKey(id.toString());
    }

    public static boolean hidden(ItemStack stack) {
        return retired(stack) || stack.is(CREATIVE_ONLY) || stack.getItem() instanceof net.minecraft.world.item.SpawnEggItem
            || POLICY.retired_resources.contains(id(stack).toString());
    }

    static final net.minecraft.tags.TagKey<Item> DISABLED_BACKPACKS = net.minecraft.tags.TagKey.create(
        net.minecraft.core.registries.Registries.ITEM, ResourceLocation.parse("mc_mod:disabled_backpack_items"));
    private static final net.minecraft.tags.TagKey<Item> CREATIVE_ONLY = net.minecraft.tags.TagKey.create(
        net.minecraft.core.registries.Registries.ITEM, ResourceLocation.parse("mc_mod:creative_only"));

    private static void creative(BuildCreativeModeTabContentsEvent event) {
        var tab = event.getTabKey().location();
        if (event.getTab() == net.p3pp3rf1y.sophisticatedbackpacks.init.ModItems.CREATIVE_TAB.get()) {
            BuiltInRegistries.ITEM.getTagOrEmpty(DISABLED_BACKPACKS).forEach(holder -> {
                var stack = holder.value().getDefaultInstance();
                if (!event.getParentEntries().contains(stack)) event.accept(stack);
            });
        }
        if (tab.equals(ResourceLocation.withDefaultNamespace("combat"))) event.accept(LIGHT_CROSSBOW);
        if (tab.equals(ResourceLocation.withDefaultNamespace("ingredients"))) LININGS.forEach(item -> event.accept(item));
    }

    private static void shieldTooltip(ItemTooltipEvent event) {
        var block = CombatEquipment.blocking(event.getItemStack());
        if (block != null) event.getToolTip().add(Component.translatable("mc_mod_rules.shield.melee",
            Math.round(block.ratio() * 1000) / 10f, block.cap()).withStyle(ChatFormatting.GRAY));
    }

    private static void shieldBlock(LivingShieldBlockEvent event) {
        if (!event.getBlocked() || event.getDamageSource().is(DamageTypeTags.IS_PROJECTILE)) return;
        var block = CombatEquipment.blocking(event.getEntity().getUseItem());
        if (block != null) event.setBlockedDamage(Math.min(event.getOriginalBlockedDamage() * block.ratio(), block.cap()));
    }

    /** Called only on rewards. A player's own pack, dropped items and crafting inputs keep their components. */
    public static ItemStack reward(ItemStack stack) {
        var id = id(stack);
        String replacement = POLICY.retired_vanilla.getOrDefault(id.toString(), POLICY.loot_materials.get(id.toString()));
        if (retiredModItem(id)) replacement = retiredMaterial(id);
        else if (stack.is(Items.DIAMOND) || stack.is(Items.EMERALD)) replacement = CreatureResources.material(id.toString());
        if (replacement == null) return stack;
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(replacement)), stack.getCount());
    }

    private static String retiredMaterial(ResourceLocation id) {
        if (id.getNamespace().equals("spartan_weaponry_unofficial")) {
            String name = id.getPath();
            if (name.startsWith("wood") || name.contains("_wood")) return "tfc:wood/lumber/oak";
            if (name.startsWith("stone") || name.contains("_stone")) return "tfc:rock/loose/chert";
            if (name.startsWith("copper") || name.contains("bronze")) return "tfc:ore/small_native_copper";
            if (name.startsWith("gold") || name.contains("_gold")) return "tfc:ore/small_native_gold";
        }
        return "tfc:ore/small_hematite";
    }

    public static ItemStack equippedReward(Mob mob, ItemStack stack) {
        return mob.getPersistentData().getBoolean(Garrisons.REINFORCEMENT) && EquipmentLoot.restrictedDrop(stack) ? ItemStack.EMPTY : reward(stack);
    }

    private static void monsterDrops(LivingDropsEvent event) {
        // These mobs can spill player-filled inventories alongside their native loot-table rewards.
        if (!(event.getEntity() instanceof Mob mob) || mob instanceof net.minecraft.world.entity.TamableAnimal
                || mob instanceof net.minecraft.world.entity.animal.horse.AbstractHorse
                || mob instanceof net.minecraft.world.entity.npc.InventoryCarrier) return;
        if (mob.getPersistentData().getBoolean(Garrisons.REINFORCEMENT)) event.getDrops().removeIf(entity ->
            !entity.getPersistentData().getBoolean("mcmod_returned_equipment") && EquipmentLoot.restrictedDrop(entity.getItem()));
        for (var entity : event.getDrops()) {
            var before = entity.getItem();
            if (entity.getPersistentData().getBoolean("mcmod_returned_equipment")) continue;
            var after = CreatureResources.drop(before, mob);
            if (after != before) entity.setItem(after);
        }
    }

    public static void replaceDisplayStack(CompoundTag stack) {
        if (!stack.contains("id")) return;
        var before = BuiltInRegistries.ITEM.get(ResourceLocation.parse(stack.getString("id"))).getDefaultInstance();
        var after = reward(before);
        if (after != before) {
            stack.putString("id", id(after).toString());
            stack.remove("components");
            stack.remove("tag");
        }
    }

    public static MerchantOffer trade(MerchantOffer offer) {
        if (retired(offer.getBaseCostA()) || retired(offer.getCostB())) return null;
        var result = CreatureResources.sale(offer.getResult());
        ItemCost cost = tradeCost(offer.getItemCostA());
        var extra = offer.getItemCostB().map(SurvivalEquipment::tradeCost);
        if (result == offer.getResult() && cost == offer.getItemCostA() && extra.equals(offer.getItemCostB())) return offer;
        return MerchantOfferAccessor.mcmod$offer(cost, extra, result, offer.getUses(), offer.getMaxUses(),
            offer.shouldRewardExp(), offer.getSpecialPriceDiff(), offer.getDemand(), offer.getPriceMultiplier(), offer.getXp());
    }

    private static ItemCost tradeCost(ItemCost cost) {
        String equivalent = merchantMetal(id(cost.itemStack()).toString());
        return equivalent == null ? cost : new ItemCost(BuiltInRegistries.ITEM.get(ResourceLocation.parse(equivalent)).builtInRegistryHolder(),
            cost.count(), cost.components());
    }

    public static String merchantMetal(String id) {
        return switch (id) {
            case "minecraft:iron_ingot" -> "tfc:metal/ingot/wrought_iron";
            case "minecraft:gold_ingot" -> "tfc:metal/ingot/gold";
            case "minecraft:copper_ingot" -> "tfc:metal/ingot/copper";
            case "minecraft:emerald" -> "tfc:gem/emerald";
            case "minecraft:diamond" -> "tfc:gem/diamond";
            default -> CreatureResources.material(id);
        };
    }
}
