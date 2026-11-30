package local.mcmod.rules;

import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.dries007.tfc.common.blocks.ExtendedProperties;
import net.dries007.tfc.common.blocks.MoltenFluidBlock;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.blocks.wood.HorizontalSupportBlock;
import net.dries007.tfc.common.blocks.wood.VerticalSupportBlock;
import net.dries007.tfc.common.blocks.wood.Wood;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.fluids.FluidHolder;
import net.dries007.tfc.common.fluids.MoltenFluid;
import net.dries007.tfc.common.items.PropickItem;
import net.dries007.tfc.common.recipes.outputs.ItemStackModifier;
import net.dries007.tfc.common.recipes.outputs.ItemStackModifierType;
import net.dries007.tfc.common.recipes.outputs.ItemStackModifiers;
import net.dries007.tfc.util.registry.RegistrationHelpers;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.BucketItem;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class IndustrialMaterials {
    private static final String NS = "mc_mod_rules";
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NS);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NS);
    private static final DeferredRegister<ItemStackModifierType<?>> OUTPUT_MODIFIERS =
        DeferredRegister.create(ItemStackModifiers.KEY, NS);
    private static final Supplier<ItemStackModifierType<CopyFoodCreationDate>> COPY_FOOD_CREATION_DATE =
        OUTPUT_MODIFIERS.register("copy_food_creation_date", () -> new ItemStackModifierType<>(
            MapCodec.unit(CopyFoodCreationDate.INSTANCE), StreamCodec.unit(CopyFoodCreationDate.INSTANCE)));
    private static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> MACHINES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, NS);
    static final net.neoforged.neoforge.registries.DeferredBlock<MineSteamEngine> MINE_ENGINE =
        BLOCKS.register("mine_steam_engine", () -> new MineSteamEngine(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK)));
    static final Supplier<net.minecraft.world.level.block.entity.BlockEntityType<MineSteamEngine.Engine>> MINE_ENGINE_TYPE =
        MACHINES.register("mine_steam_engine", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(
            MineSteamEngine.Engine::new, MINE_ENGINE.get()).build(null));
    static { ITEMS.registerSimpleBlockItem("mine_steam_engine", MINE_ENGINE); }
    static final DeferredBlock<VerticalSupportBlock> IRON_BANDED_VERTICAL_SUPPORT =
        BLOCKS.register("iron_banded_vertical_support", () -> new VerticalSupportBlock(supportProperties()));
    static final DeferredBlock<HorizontalSupportBlock> IRON_BANDED_HORIZONTAL_SUPPORT =
        BLOCKS.register("iron_banded_horizontal_support", () -> new HorizontalSupportBlock(supportProperties()));
    static final DeferredItem<StandingAndWallBlockItem> IRON_BANDED_SUPPORT = ITEMS.register("iron_banded_support", () ->
        new StandingAndWallBlockItem(IRON_BANDED_VERTICAL_SUPPORT.get(), IRON_BANDED_HORIZONTAL_SUPPORT.get(),
            new Item.Properties(), Direction.DOWN));
    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, NS);
    private static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.FLUID_TYPES, NS);

    public static final Metal INDUSTRIAL = new Metal("industrial_steel");
    public static final Metal TUNGSTEN = new Metal("tungsten_steel");
    public static final Metal CHROMATIC = new Metal("chromatic_steel");
    public static final DeferredItem<Item> INDUSTRIAL_BILLET = ITEMS.registerSimpleItem("industrial_steel_billet");
    public static final DeferredItem<Item> TUNGSTEN_BILLET = ITEMS.registerSimpleItem("tungsten_steel_billet");
    public static final DeferredItem<Item> OILED_CHARCOAL = registerFuel("oiled_charcoal", 6000);
    static final DeferredItem<Item> FUEL_CANISTER =
        ITEMS.registerSimpleItem("fuel_canister", new Item.Properties().stacksTo(1));
    static final DeferredItem<Item> FURNACE_COAL_TAR_CANISTER = filledFuelCanister("furnace_coal_tar_canister");
    static final DeferredItem<Item> SHALE_FUEL_OIL_CANISTER = filledFuelCanister("shale_fuel_oil_canister");
    public static final FluidHolder<BaseFlowingFluid> FURNACE_COAL_TAR =
        registerFuelOil("furnace_coal_tar", FURNACE_COAL_TAR_CANISTER, 1150, 5000);
    public static final FluidHolder<BaseFlowingFluid> SHALE_FUEL_OIL =
        registerFuelOil("shale_fuel_oil", SHALE_FUEL_OIL_CANISTER, 950, 2000);
    private static final DeferredRegister<ArmorMaterial> ARMOR = DeferredRegister.create(Registries.ARMOR_MATERIAL, NS);
    private static final net.minecraft.core.Holder<ArmorMaterial> CHROMATIC_ARMOR = ARMOR.register("chromatic_steel", () ->
        new ArmorMaterial(Map.of(ArmorItem.Type.HELMET, 3, ArmorItem.Type.CHESTPLATE, 8, ArmorItem.Type.LEGGINGS, 6,
            ArmorItem.Type.BOOTS, 3, ArmorItem.Type.BODY, 8), 23, SoundEvents.ARMOR_EQUIP_NETHERITE,
            () -> Ingredient.EMPTY, List.of(new ArmorMaterial.Layer(
                ResourceLocation.fromNamespaceAndPath(NS, "chromatic_steel"))), 3, .1f));
    public static final DeferredItem<Item> INDUSTRIAL_HEAD = head("industrial_steel_drill_head", 4096);
    public static final DeferredItem<Item> TUNGSTEN_HEAD = head("tungsten_steel_drill_head", 16384);
    private static final List<Supplier<Block>> ORES = List.of(ore("poor"), ore("normal"), ore("rich"));
    private static final List<DeferredItem<BlockItem>> REFRACTORY_BRICKS = List.of(
        refractoryBricks("reinforced_silica_bricks"), refractoryBricks("reinforced_dolomite_bricks"));

    static {
        ITEMS.registerSimpleItem("raw_coal_powder");
        ITEMS.registerSimpleItem("wet_coal_briquette");
        registerFuel("coal_briquette", 10800);
        ITEMS.registerSimpleItem("sealed_coal_packet");
        registerFuel("metallurgical_coke", 8000);
        ITEMS.registerSimpleItem("steel_condenser_head");
        ITEMS.registerSimpleItem("advanced_condenser_head");
        ITEMS.registerSimpleItem("ore/oil_shale");
        var oilShaleOre = BLOCKS.registerSimpleBlock("ore/oil_shale/shale",
            BlockBehaviour.Properties.ofFullCopy(Blocks.COAL_ORE).requiresCorrectToolForDrops());
        ITEMS.registerSimpleBlockItem(oilShaleOre);
        for (String name : List.of("industrial_steel_double_ingot", "industrial_steel_sheet", "rolling_die",
                "tungsten_concentrate", "tungsten_pellet", "tungsten_charge",
                "poor_copper_concentrate", "normal_copper_concentrate", "rich_copper_concentrate", "small_copper_concentrate",
                "refined_kaolin", "kaolin_tailings", "refractory_grog", "unfired_grog_channel", "unfired_grog_fire_brick",
                "cassiterite_concentrate", "cassiterite_charge", "chromite_grit", "chromite_concentrate", "chromite_charge",
                "unsealed_coal_packet")) {
            ITEMS.registerSimpleItem(name);
        }
        for (String metal : List.of("iron", "zinc", "bismuth", "nickel", "silver", "gold")) {
            for (String grade : List.of("small", "poor", "normal", "rich")) {
                ITEMS.registerSimpleItem(grade + "_" + metal + "_concentrate");
            }
        }
        for (String part : List.of("double_ingot", "sheet", "double_sheet", "unfinished_helmet",
                "unfinished_chestplate", "unfinished_greaves", "unfinished_boots")) ITEMS.registerSimpleItem("chromatic_steel_" + part);
        armor("helmet", ArmorItem.Type.HELMET, 940);
        armor("chestplate", ArmorItem.Type.CHESTPLATE, 1280);
        armor("greaves", ArmorItem.Type.LEGGINGS, 1200);
        armor("boots", ArmorItem.Type.BOOTS, 1040);
    }

    private static DeferredItem<Item> registerFuel(String name, int ticks) {
        return ITEMS.registerItem(name, properties -> new Item(properties) {
            @Override public int getBurnTime(ItemStack stack, @Nullable RecipeType<?> recipeType) { return ticks; }
        });
    }

    private static DeferredItem<Item> filledFuelCanister(String name) {
        return ITEMS.registerItem(name, properties -> new Item(properties.stacksTo(1).craftRemainder(FUEL_CANISTER.get())));
    }

    private static FluidHolder<BaseFlowingFluid> registerFuelOil(String name, Supplier<Item> canister, int density, int viscosity) {
        return RegistrationHelpers.registerFluid(TYPES, FLUIDS, name, name, "flowing_" + name,
            properties -> properties.bucket(canister),
            () -> new FluidType(FluidType.Properties.create().descriptionId("fluid." + NS + "." + name)
                .canConvertToSource(false).canHydrate(false).density(density).viscosity(viscosity)) {
                // Fluid Logistics uses Fluid.getBucket() for its fuel lookup.
                @Override public ItemStack getBucket(FluidStack stack) { return ItemStack.EMPTY; }
            }, BaseFlowingFluid.Source::new, BaseFlowingFluid.Flowing::new);
    }

    public static boolean isFuelOil(Fluid fluid) {
        return FURNACE_COAL_TAR.getSource().isSame(fluid) || SHALE_FUEL_OIL.getSource().isSame(fluid);
    }

    private static void armor(String part, ArmorItem.Type type, int durability) {
        ITEMS.register("chromatic_steel_" + part, () -> new ArmorItem(CHROMATIC_ARMOR, type,
            new Item.Properties().durability(durability).rarity(Rarity.EPIC)));
    }
    private IndustrialMaterials() {}

    private enum CopyFoodCreationDate implements ItemStackModifier {
        INSTANCE;

        @Override public ItemStack apply(ItemStack stack, ItemStack input, Context context) {
            var food = FoodCapability.get(input);
            if (food != null) FoodCapability.setCreationDate(stack, food.getCreationDate());
            return stack;
        }

        @Override public boolean dependsOnInput() { return true; }

        @Override public ItemStackModifierType<?> type() { return COPY_FOOD_CREATION_DATE.get(); }
    }

    private static DeferredItem<BlockItem> refractoryBricks(String name) {
        var block = BLOCKS.register(name, () -> new Block(BlockBehaviour.Properties.ofFullCopy(TFCBlocks.REINFORCED_FIRE_BRICKS.get())));
        return ITEMS.registerSimpleBlockItem(name, block);
    }

    private static ExtendedProperties supportProperties() {
        return ExtendedProperties.of(Wood.OAK.woodColor()).sound(SoundType.WOOD).instrument(NoteBlockInstrument.BASS)
            .strength(1).noOcclusion().flammableLikeLogs();
    }

    public static final class Metal {
        public final FluidHolder<BaseFlowingFluid> liquid;
        public final DeferredItem<Item> ingot;
        private final Supplier<MoltenFluidBlock> block;
        private final Supplier<BucketItem> bucket;

        private Metal(String name) {
            String path = "metal/" + name;
            liquid = RegistrationHelpers.registerFluid(TYPES, FLUIDS, path, path, "metal/flowing_" + name,
                p -> p.block(this::block).bucket(this::bucket).explosionResistance(100),
                () -> new FluidType(FluidType.Properties.create().descriptionId("fluid." + NS + "." + name)
                    .lightLevel(15).density(3000).viscosity(6000).temperature(1500)
                    .canConvertToSource(false).canDrown(false).canExtinguish(false).canHydrate(false)),
                MoltenFluid.Source::new, MoltenFluid.Flowing::new);
            block = BLOCKS.register(path, () -> new MoltenFluidBlock(liquid::getSource, BlockBehaviour.Properties.ofFullCopy(Blocks.LAVA)));
            bucket = ITEMS.register("bucket/" + name, () -> new BucketItem(liquid.getSource(), new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
            ingot = ITEMS.registerSimpleItem(name + "_ingot");
        }

        private LiquidBlock block() {
            return block.get();
        }

        private Item bucket() { return bucket.get(); }
    }

    private static Supplier<Block> ore(String grade) {
        String piece = "ore/" + grade + "_wolframite";
        ITEMS.registerSimpleItem(piece);
        String name = piece + "/granite";
        var ore = BLOCKS.registerSimpleBlock(name,
            BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE).requiresCorrectToolForDrops());
        ITEMS.registerSimpleBlockItem(name, ore);
        return ore;
    }

    private static DeferredItem<Item> head(String name, int life) {
        return ITEMS.registerSimpleItem(name, new Item.Properties().durability(life));
    }

    public static boolean isHead(ItemStack stack) {
        return stack.is(INDUSTRIAL_HEAD) || stack.is(TUNGSTEN_HEAD);
    }

    static void register(IEventBus bus) {
        MACHINES.register(bus);
        bus.addListener(MineSteamEngine::capabilities);
        bus.addListener(IndustrialMaterials::canisterCapabilities);
        ITEMS.register(bus);
        BLOCKS.register(bus);
        FLUIDS.register(bus);
        TYPES.register(bus);
        ARMOR.register(bus);
        OUTPUT_MODIFIERS.register(bus);
        bus.addListener(IndustrialMaterials::setup);
        bus.addListener(IndustrialMaterials::creativeTab);
    }

    private static void canisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(Capabilities.FluidHandler.ITEM, (stack, context) -> new FuelCanisterHandler(stack),
            FUEL_CANISTER, FURNACE_COAL_TAR_CANISTER, SHALE_FUEL_OIL_CANISTER);
    }

    private static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> PropickItem.registerRepresentative(ORES.get(1).get(), ORES.get(0).get(), ORES.get(2).get()));
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        var tab = event.getTabKey().location();
        if (tab.equals(ResourceLocation.withDefaultNamespace("building_blocks"))) {
            REFRACTORY_BRICKS.forEach(item -> event.accept(item.get()));
        } else if (tab.equals(ResourceLocation.withDefaultNamespace("ingredients"))) {
            ITEMS.getEntries().stream().filter(item -> !REFRACTORY_BRICKS.contains(item)).forEach(item -> event.accept(item.get()));
        }
    }
}
