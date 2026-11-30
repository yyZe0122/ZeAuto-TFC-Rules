package local.mcmod.rules.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import mezz.jei.api.registration.IIngredientAliasRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.dries007.tfc.config.TFCConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = "mc_mod_rules", value = Dist.CLIENT)
public final class WorkshopHints {
    private record Group(String key, List<String> aliases, List<ResourceLocation> items) {}
    private static final List<String> MINED_GRADES = List.of("poor", "normal", "rich");
    private static final List<Group> groups = new ArrayList<>();
    private static final Map<ResourceLocation, List<String>> hints = new HashMap<>();

    static {
        group("copper_mill", "create:water_wheel create:shaft create:cogwheel create:large_cogwheel create:gearbox create:vertical_gearbox create:millstone", "铜期水磨", "铜期选矿", "copper-age water mill");
        group("bronze_machines", "create:large_water_wheel create:windmill_bearing create:mechanical_saw", "青铜机械", "bronze machines");
        group("iron_machines", "create:mechanical_press create:mechanical_mixer create:crushing_wheel create:belt_connector create:mechanical_pump create:encased_fan create:deployer create:mechanical_crafter", "锻铁机械", "熟铁机械", "wrought iron machines");
        group("steel_machines", "create:mechanical_arm create:rotation_speed_controller create:steam_engine create:track_station create:brass_funnel create:brass_tunnel create:precision_mechanism", "钢级机械", "钢机械", "steel machines");
        group("copper", "tfc:ore/small_native_copper", "铜矿粒", "surface copper");
        group("malachite", "tfc:ore/small_malachite", "铜矿粒", "surface copper");
        group("tetra", "tfc:ore/small_tetrahedrite", "铜矿粒", "surface copper");
        var copperOres = List.of("native_copper", "malachite", "tetrahedrite");
        var otherOres = List.of("hematite", "magnetite", "limonite", "sphalerite", "bismuthinite",
            "garnierite", "native_silver", "native_gold");
        var surfaceOres = new ArrayList<>(copperOres);
        surfaceOres.addAll(otherOres);
        addGroup("copper_ore_processing", orePieces(copperOres, MINED_GRADES),
            "铜矿选矿", "铜矿粉", "copper ore processing", alias("ore_processing"));
        addGroup("metal_ore_processing", orePieces(otherOres, MINED_GRADES), alias("ore_processing"));
        addGroup("small_ore_processing", orePieces(surfaceOres, List.of("small")), alias("surface_ore_processing"));
        addGroup("magnetite_uses", orePieces(List.of("magnetite"), List.of("small", "poor", "normal", "rich")),
            alias("magnetite_compass"), alias("magnetite_backpack"));
        addGroup("cassiterite_ore_processing", orePieces(List.of("cassiterite"), MINED_GRADES),
            alias("ore_processing"), alias("cassiterite_washing"));
        group("small_cassiterite_processing", "tfc:ore/small_cassiterite",
            alias("surface_ore_processing"), alias("cassiterite_washing"));

        group("copper_concentrate", "mc_mod_rules:poor_copper_concentrate mc_mod_rules:normal_copper_concentrate mc_mod_rules:rich_copper_concentrate",
            "铜精矿", "copper concentrate", alias("concentrate_smelt"));
        var minedConcentrates = new ArrayList<ResourceLocation>();
        var smallConcentrates = new ArrayList<>(List.of(ResourceLocation.parse("mc_mod_rules:small_copper_concentrate")));
        for (String metal : List.of("iron", "zinc", "bismuth", "nickel", "silver", "gold")) {
            for (String grade : MINED_GRADES) {
                minedConcentrates.add(ResourceLocation.fromNamespaceAndPath("mc_mod_rules", grade + "_" + metal + "_concentrate"));
            }
            smallConcentrates.add(ResourceLocation.fromNamespaceAndPath("mc_mod_rules", "small_" + metal + "_concentrate"));
        }
        addGroup("mined_concentrate", minedConcentrates, alias("concentrate_smelt"));
        addGroup("small_concentrate", smallConcentrates, alias("concentrate_smelt"), alias("small_concentrate"));
        group("cassiterite_processing", "mc_mod_rules:cassiterite_concentrate",
            "锡石水选", "cassiterite washing", "tin concentrate", alias("concentrate_smelt"));
        group("concentrate_charge", "mc_mod_rules:cassiterite_charge",
            "锡石水选", "cassiterite washing", "tin concentrate");
        group("chromite_processing", "mc_mod_rules:chromite_concentrate",
            "铬铁水选", "chromite washing", "chromite concentrate");
        group("concentrate_charge", "mc_mod_rules:chromite_charge",
            "铬铁水选", "chromite washing", "chromite concentrate");
        group("chromite_grit", "mc_mod_rules:chromite_grit", "铬铁水选", "chromite washing");
        group("wolframite_washing", "mc_mod_rules:ore/poor_wolframite mc_mod_rules:ore/normal_wolframite mc_mod_rules:ore/rich_wolframite",
            "黑钨水选", "wolframite washing");
        group("kaolin_washing", "tfc:kaolin_clay mc_mod_rules:refined_kaolin mc_mod_rules:kaolin_tailings",
            "高岭土湿选", "kaolin washing");
        group("refractory_grog", "mc_mod_rules:refractory_grog mc_mod_rules:unfired_grog_channel mc_mod_rules:unfired_grog_fire_brick",
            "耐火熟料", "refractory grog");
        group("reinforced_furnace_lining", "mc_mod_rules:reinforced_silica_bricks mc_mod_rules:reinforced_dolomite_bricks",
            "工程炉衬", "reinforced furnace lining");
        group("metallurgical_coke", "mc_mod_rules:metallurgical_coke", "冶金块焦", "metallurgical coke");
        group("unsealed_coal_packet", "mc_mod_rules:unsealed_coal_packet", "钢锤封包", "seal coal packet");
        group("clay", "tfc:plant/athyrium_fern tfc:plant/canna tfc:plant/goldenrod tfc:plant/pampas_grass tfc:plant/perovskia tfc:plant/water_canna", "找黏土", "找粘土", "clay indicator");
        group("clay_from_sand", "tfc:sand/black tfc:sand/brown tfc:sand/green tfc:sand/pink tfc:sand/red tfc:sand/white tfc:sand/yellow",
            alias("clay_washing"));
        group("clay_from_claystone", "tfc:rock/gravel/claystone", alias("clay_washing"));
        group("clay_from_shale", "tfc:rock/gravel/shale", alias("clay_washing"));
        group("clay_from_kaolin_tailings", "mc_mod_rules:kaolin_tailings", alias("clay_washing"));
        group("pyrite_sulfur", "tfc:ore/pyrite tfc:gem/pyrite tfc:powder/pyrite", alias("pyrite_sulfur"));
        var smallVessels = new ArrayList<>(List.of(ResourceLocation.parse("tfc:ceramic/vessel")));
        var largeVessels = new ArrayList<>(List.of(ResourceLocation.parse("tfc:ceramic/large_vessel")));
        for (var dye : DyeColor.values()) {
            smallVessels.add(ResourceLocation.parse("tfc:ceramic/" + dye.getName() + "_glazed_vessel"));
            largeVessels.add(ResourceLocation.parse("tfc:ceramic/large_vessel/" + dye.getName()));
        }
        addGroup("small_food", smallVessels, "食物保鲜", "food preservation");
        addGroup("large_food", largeVessels, "食物保鲜", "food preservation");
        group("backpack_food", "sophisticatedbackpacks:backpack sophisticatedbackpacks:copper_backpack sophisticatedbackpacks:iron_backpack sophisticatedbackpacks:gold_backpack", "随身储物", "travel storage");
        group("raw_hide", "tfc:small_raw_hide tfc:medium_raw_hide tfc:large_raw_hide", "制皮", "leatherworking");
        group("soaked_hide", "tfc:small_soaked_hide tfc:medium_soaked_hide tfc:large_soaked_hide", "制皮", "leatherworking");
        group("scraped_hide", "tfc:small_scraped_hide tfc:medium_scraped_hide tfc:large_scraped_hide", "制皮", "leatherworking");
        group("prepared_hide", "tfc:small_prepared_hide tfc:medium_prepared_hide tfc:large_prepared_hide", "制皮", "leatherworking");
        group("jute", "tfc:jute", "做粗麻布", "burlap");
        group("fiber", "tfc:jute_fiber", "做粗麻布", "burlap");
        group("clutch", "create:clutch", "动力总闸", "停机", "power cutoff");
        var barrels = new ArrayList<ResourceLocation>();
        for (String wood : "acacia ash aspen birch blackwood chestnut douglas_fir hickory kapok mangrove maple oak palm pine rosewood sequoia spruce sycamore white_cedar willow".split(" ")) barrels.add(ResourceLocation.fromNamespaceAndPath("tfc", "wood/barrel/" + wood));
        for (String wood : "araucaria baobab beech cypress eucalyptus fig ginkgo hevea ipe ironwood mahoe mahogany teak tualang".split(" ")) barrels.add(ResourceLocation.fromNamespaceAndPath("afc", "wood/barrel/" + wood));
        addGroup("barrel", barrels, "封桶", "barrel processing");
        addGroup("river_freight", barrels.stream().map(id -> id.withPath(id.getPath().replace("wood/barrel/", "wood/boat/"))).toList(),
            "货船", "箱船", "chest boat", "river freight");
    }

    private static List<ResourceLocation> orePieces(List<String> ores, List<String> grades) {
        return ores.stream().flatMap(ore -> grades.stream().map(grade ->
            ResourceLocation.fromNamespaceAndPath("tfc", "ore/" + grade + "_" + ore))).toList();
    }

    private static String alias(String key) {
        return "mc_mod_rules.workshop.alias." + key;
    }

    private static void group(String key, String names, String... aliases) {
        addGroup(key, java.util.Arrays.stream(names.split(" ")).map(ResourceLocation::parse).toList(), aliases);
    }

    private static void addGroup(String key, List<ResourceLocation> items, String... aliases) {
        groups.add(new Group(key, List.of(aliases), items));
        for (var id : items) hints.computeIfAbsent(id, item -> new ArrayList<>()).add(key);
    }

    private static Item item(ResourceLocation id) {
        return BuiltInRegistries.ITEM.getOptional(id).orElseThrow();
    }

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        var id = BuiltInRegistries.ITEM.getKey(event.getItemStack().getItem());
        for (String key : hints.getOrDefault(id, List.of())) {
            event.getToolTip().add(Component.translatable("mc_mod_rules.workshop." + key).withStyle(ChatFormatting.GRAY));
        }
        if (!id.getNamespace().equals("mc_mod_rules")) return;

        int temperature = switch (id.getPath()) {
            case "wet_coal_briquette" -> 200;
            case "sealed_coal_packet" -> 1200;
            case "ore/oil_shale" -> 500;
            default -> 0;
        };
        if (temperature > 0) {
            var heat = TFCConfig.CLIENT.heatTooltipStyle.get().formatColored(temperature);
            var key = "mc_mod_rules.fuel." + id.getPath().replace('/', '.');
            event.getToolTip().add(Component.translatable(key, heat).withStyle(ChatFormatting.GRAY));
        }
    }

    static void registerAliases(IIngredientAliasRegistration registration) {
        for (var group : groups) {
            var aliases = group.aliases().stream().map(key -> Component.translatable(key).getString()).toList();
            for (var id : group.items()) {
                registration.addAliases(item(id), aliases);
            }
        }
        material(registration, "tfc:metal/ingot/wrought_iron", "熟铁锭", "锻铁锭", "wrought iron ingot");
        material(registration, "tfc:metal/sheet/wrought_iron", "铁板", "熟铁板", "iron sheet");
        material(registration, "tfc:metal/sheet/copper", "铜板", "铜片", "copper plate", "copper sheet");
        material(registration, "tfc:metal/sheet/brass", "黄铜板", "黄铜片", "brass plate", "brass sheet");
        material(registration, "tfc:metal/ingot/brass", "黄铜锭", "brass ingot");
        material(registration, "tfc:metal/ingot/zinc", "锌锭", "zinc ingot");
    }

    private static void material(IIngredientAliasRegistration registration, String id, String... aliases) {
        for (String alias : aliases) registration.addAlias(item(ResourceLocation.parse(id)), alias);
    }

    static void registerInfo(IRecipeRegistration registration) {
        for (var group : groups) {
            List<ItemStack> items = group.items().stream().map(id -> item(id).getDefaultInstance()).toList();
            var hint = Component.translatable("mc_mod_rules.workshop." + group.key());
            if (group.key().equals("barrel")) {
                registration.addItemStackInfo(items, hint, Component.translatable("mc_mod_rules.workshop.barrel_side"));
            } else {
                registration.addItemStackInfo(items, hint);
            }
        }
    }
}
