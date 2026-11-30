package local.mcmod.rules;

import com.eerussianguy.firmalife.common.blockentities.ClimateReceiver;
import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.api.contraption.BlockMovementChecks.CheckResult;
import java.util.Optional;
import java.util.function.Supplier;
import net.dries007.tfc.common.blockentities.LargeVesselBlockEntity;
import net.dries007.tfc.common.blocks.ExtendedProperties;
import net.dries007.tfc.common.blocks.LargeVesselBlock;
import net.dries007.tfc.common.blocks.TooltipBlock;
import net.dries007.tfc.common.blocks.devices.SealableDeviceBlock;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.component.food.FoodTrait;
import net.dries007.tfc.common.component.size.Size;
import net.dries007.tfc.common.component.size.Weight;
import net.dries007.tfc.common.items.TooltipBlockItem;
import net.dries007.tfc.config.TFCConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class MetalFoodVesselBlock extends SealableDeviceBlock {
    public static final String MOD_ID = "mc_mod_rules";
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MOD_ID);

    public static final DeferredBlock<MetalFoodVesselBlock> WROUGHT_IRON = registerBlock("wrought_iron_food_vessel",
        () -> new MetalFoodVesselBlock(4, VesselPreservation.WROUGHT_IRON, VesselPreservation.CELLAR_WROUGHT_IRON));
    public static final DeferredBlock<MetalFoodVesselBlock> STEEL = registerBlock("steel_food_vessel",
        () -> new MetalFoodVesselBlock(6, VesselPreservation.STEEL, VesselPreservation.CELLAR_STEEL));
    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MetalFoodVesselBlockEntity>> ENTITY =
        BLOCK_ENTITIES.register("metal_food_vessel",
            () -> BlockEntityType.Builder.of(MetalFoodVesselBlockEntity::new, WROUGHT_IRON.get(), STEEL.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<MetalFoodVesselMenu>> MENU =
        MENUS.register("metal_food_vessel", () -> IMenuTypeExtension.create(MetalFoodVesselMenu::fromNetwork));

    private final int columns;
    private final Holder<FoodTrait> sealedTrait;
    private final Holder<FoodTrait> cellarTrait;

    private MetalFoodVesselBlock(int columns, Holder<FoodTrait> sealedTrait, Holder<FoodTrait> cellarTrait) {
        super(ExtendedProperties.of(Blocks.IRON_BLOCK).noOcclusion().requiresCorrectToolForDrops().blockEntity(ENTITY));
        this.columns = columns;
        this.sealedTrait = sealedTrait;
        this.cellarTrait = cellarTrait;
    }

    private static DeferredBlock<MetalFoodVesselBlock> registerBlock(String id, Supplier<MetalFoodVesselBlock> factory) {
        var block = BLOCKS.register(id, factory);
        ITEMS.register(id, () -> new TooltipBlockItem(block.get(), new Item.Properties().stacksTo(Weight.HEAVY.stackSize)));
        return block;
    }

    public static void register(IEventBus bus) {
        VesselPreservation.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        bus.addListener((RegisterCapabilitiesEvent event) ->
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ENTITY.get(), MetalFoodVesselBlockEntity::getSidedInventory));
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() ->
            BlockMovementChecks.registerMovementAllowedCheck(MetalFoodVesselBlock::checkMovement)));
    }

    private static CheckResult checkMovement(BlockState state, Level level, BlockPos pos) {
        if (state.getBlock() instanceof MetalFoodVesselBlock
            && level.getBlockEntity(pos) instanceof MetalFoodVesselBlockEntity vessel) {
            var inventory = vessel.getInventory();
            for (int slot = 0; slot < inventory.getSlots(); slot++) {
                if (!inventory.getStackInSlot(slot).isEmpty()) return CheckResult.FAIL;
            }
        } else if (state.getBlock() instanceof LargeVesselBlock
            && level.getBlockEntity(pos) instanceof LargeVesselBlockEntity vessel) {
            if (state.getValue(SEALED) && vessel instanceof VesselPreservation.ClayCellarState cellar
                && cellar.mcmod$isInCellar()) return CheckResult.FAIL;
            var inventory = vessel.getInventory();
            for (int slot = 0; slot < inventory.getSlots(); slot++) {
                if (FoodCapability.hasTrait(inventory.getStackInSlot(slot), VesselPreservation.CELLAR_CLAY)) {
                    return CheckResult.FAIL;
                }
            }
        }
        return CheckResult.PASS;
    }

    int columns() {
        return columns;
    }

    Holder<FoodTrait> sealedTrait(boolean inCellar) {
        return inCellar ? cellarTrait : sealedTrait;
    }

    @Override
    public Size getSize(ItemStack stack) {
        return Size.HUGE;
    }

    @Override
    public Weight getWeight(ItemStack stack) {
        return VesselPreservation.contents(stack).stream().anyMatch(item -> !item.isEmpty()) ? Weight.VERY_HEAVY : Weight.HEAVY;
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return TFCConfig.CLIENT.displayItemContentsAsImages.get()
            ? TooltipBlock.buildInventoryTooltip(VesselPreservation.contents(stack), columns, 3) : Optional.empty();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(SEALED) ? LargeVesselBlock.CLOSED_SHAPE : LargeVesselBlock.OPENED_SHAPE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return TFCConfig.SERVER.largeVesselEnableRedstoneSeal.get() && state.getValue(POWERED)
            ? state.setValue(SEALED, true) : state;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel) {
            level.getBlockEntity(pos, ENTITY.get()).ifPresent(vessel -> vessel.findClimateStation(level, pos));
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof ClimateReceiver vessel) VesselPreservation.recheckCellar(vessel, level, pos);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) {
            level.getBlockEntity(pos, ENTITY.get()).ifPresent(vessel -> serverPlayer.openMenu(vessel, data -> {
                data.writeBlockPos(pos);
                data.writeBoolean(this == STEEL.get());
            }));
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos neighborPos,
            boolean movedByPiston) {
        if (level instanceof ServerLevel && TFCConfig.SERVER.largeVesselEnableRedstoneSeal.get()) {
            level.getBlockEntity(pos, ENTITY.get()).ifPresent(vessel ->
                handleNeighborChanged(state, level, pos, vessel::sealChanged, vessel::sealChanged));
        }
    }
}
