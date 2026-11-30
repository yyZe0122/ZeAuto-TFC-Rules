package local.mcmod.rules;

import com.eerussianguy.firmalife.common.blockentities.ClimateReceiver;
import com.eerussianguy.firmalife.common.blockentities.ClimateType;
import com.eerussianguy.firmalife.common.blocks.greenhouse.ClimateStationBlock;
import com.eerussianguy.firmalife.common.blocks.greenhouse.LargePlanterBlock;
import com.eerussianguy.firmalife.common.misc.FLPOIs;
import com.eerussianguy.firmalife.config.FLConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.dries007.tfc.common.blockentities.InventoryBlockEntity;
import net.dries007.tfc.common.component.TFCComponents;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.component.food.FoodTrait;
import net.dries007.tfc.common.component.food.FoodTraits;
import net.dries007.tfc.common.component.item.ItemListComponent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class VesselPreservation {
    private static final DeferredRegister<FoodTrait> TRAITS = DeferredRegister.create(FoodTraits.KEY, "mc_mod_rules");
    static final Holder<FoodTrait> WROUGHT_IRON = registerTrait("wrought_iron_vessel", 0.35);
    static final Holder<FoodTrait> STEEL = registerTrait("steel_vessel", 0.25);
    public static final Holder<FoodTrait> CELLAR_CLAY = registerTrait("cellar_clay_vessel", 0.35);
    static final Holder<FoodTrait> CELLAR_WROUGHT_IRON = registerTrait("cellar_wrought_iron_vessel", 0.22);
    static final Holder<FoodTrait> CELLAR_STEEL = registerTrait("cellar_steel_vessel", 0.15);
    private static final List<Holder<FoodTrait>> VESSEL_TRAITS = List.of(
        FoodTraits.PRESERVED, WROUGHT_IRON, STEEL, CELLAR_CLAY, CELLAR_WROUGHT_IRON, CELLAR_STEEL);

    public interface ClayCellarState extends ClimateReceiver {
        boolean mcmod$isInCellar();
    }

    private VesselPreservation() {}

    static void register(IEventBus bus) {
        TRAITS.register(bus);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, VesselPreservation::allowPlanterShears);
    }

    private static Holder<FoodTrait> registerTrait(String name, double decay) {
        return TRAITS.register(name, () -> new FoodTrait(() -> decay, "mc_mod_rules.food_trait." + name));
    }

    private static void allowPlanterShears(PlayerInteractEvent.RightClickBlock event) {
        // With a held item, NeoForge skips the block interaction while sneaking unless explicitly allowed.
        if (event.getUseBlock().isDefault() && event.getHand() == InteractionHand.MAIN_HAND
                && event.getEntity().isShiftKeyDown() && event.getItemStack().is(Tags.Items.TOOLS_SHEAR)
                && event.getLevel().getBlockState(event.getPos()).getBlock() instanceof LargePlanterBlock) {
            event.setUseBlock(TriState.TRUE);
        }
    }

    public static ItemStack withTrait(ItemStack stack, @Nullable Holder<FoodTrait> target) {
        var food = FoodCapability.get(stack);
        if (food == null) return stack;

        var traits = food.getTraits();
        boolean hasTarget = target != null && traits.contains(target.value());
        boolean hasOther = false;
        for (var trait : VESSEL_TRAITS) {
            if (trait != target && traits.contains(trait.value())) {
                hasOther = true;
                break;
            }
        }
        if (!hasOther && (target == null || hasTarget || food.isRotten())) return stack;

        ItemStack copy = stack.copy();
        for (var trait : VESSEL_TRAITS) FoodCapability.removeTrait(copy, trait);
        return target == null ? copy : FoodCapability.applyTrait(copy, target);
    }

    static ItemStack copyWithTrait(ItemStack stack, @Nullable Holder<FoodTrait> target) {
        ItemStack changed = withTrait(stack, target);
        return changed == stack ? stack.copy() : changed;
    }

    public static void updateInventory(IItemHandlerModifiable inventory, @Nullable Holder<FoodTrait> target) {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stored = inventory.getStackInSlot(slot);
            ItemStack changed = withTrait(stored, target);
            if (changed != stored) inventory.setStackInSlot(slot, changed);
        }
    }

    public static ItemListComponent snapshot(IItemHandler inventory, Holder<FoodTrait> target) {
        List<ItemStack> contents = new ArrayList<>(inventory.getSlots());
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            contents.add(copyWithTrait(inventory.getStackInSlot(slot), target));
        }
        return new ItemListComponent(List.copyOf(contents));
    }

    public static boolean isMetalVessel(ItemStack stack) {
        return stack.getItem() instanceof BlockItem item && item.getBlock() instanceof MetalFoodVesselBlock;
    }

    static List<ItemStack> contents(ItemStack stack) {
        return stack.getOrDefault(TFCComponents.CONTENTS.get(), ItemListComponent.EMPTY).contents();
    }

    public static boolean carriesFoodVessel(Player player) {
        return hasFoodVessel(player.getInventory()) || hasFoodVessel(player.inventoryMenu.getCraftSlots())
            || isFilledVessel(player.containerMenu.getCarried());
    }

    private static boolean hasFoodVessel(Container container) {
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (isFilledVessel(container.getItem(slot))) return true;
        }
        return false;
    }

    private static boolean isFilledVessel(ItemStack stack) {
        return isMetalVessel(stack) && contents(stack).stream()
            .anyMatch(food -> !food.isEmpty() && FoodCapability.get(food) != null);
    }

    public static void queueVesselCheck(InventoryBlockEntity<?> vessel) {
        if (vessel.getLevel() instanceof ServerLevel level) {
            level.scheduleTick(vessel.getBlockPos(), vessel.getBlockState().getBlock(), 1);
        }
    }

    public static void recheckCellar(ClimateReceiver receiver, ServerLevel level, BlockPos pos) {
        boolean valid = false;
        for (BlockPos station : nearbyStations(level, pos).toList()) {
            var state = level.getBlockState(station);
            if (!(state.getBlock() instanceof ClimateStationBlock)) continue;
            var result = ClimateStationBlock.check(level, station, state);
            if (result != null && result.right().filter(positions -> positions.contains(pos)).isPresent()) valid = true;
        }
        receiver.setValid(level, pos, valid, 0, ClimateType.CELLAR);
    }

    public static void queueStationChecks(ServerLevel level, BlockPos pos) {
        nearbyStations(level, pos).forEach(station -> {
            if (level.getBlockState(station).getBlock() instanceof ClimateStationBlock block
                    && !level.getBlockTicks().hasScheduledTick(station, block)) {
                // LevelChunkTicks coalesces pending ticks for the same block and position.
                level.scheduleTick(station, block, 1);
            }
        });
    }

    private static Stream<BlockPos> nearbyStations(ServerLevel level, BlockPos pos) {
        // The outer wall can be one block beyond Firmalife's interior bounding box.
        int radius = FLConfig.SERVER.greenhouseRadius.get() + 1;
        return level.getPoiManager()
            .getInSquare(holder -> holder.is(FLPOIs.CLIMATE_STATIONS.getKey()), pos, radius, PoiManager.Occupancy.ANY)
            .map(PoiRecord::getPos)
            .filter(station -> Math.abs(station.getY() - pos.getY()) <= radius)
            .filter(level::hasChunkAt);
    }

    public static IItemHandler automation(IItemHandler inventory, BooleanSupplier sealed, boolean insert, boolean extract) {
        return new IItemHandler() {
            @Override public int getSlots() { return inventory.getSlots(); }
            @Override public int getSlotLimit(int slot) { return inventory.getSlotLimit(slot); }

            @Override
            public ItemStack getStackInSlot(int slot) {
                return sealed.getAsBoolean() ? ItemStack.EMPTY : copyWithTrait(inventory.getStackInSlot(slot), null);
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return insert && !sealed.getAsBoolean() && inventory.isItemValid(slot, stack);
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (stack.isEmpty() || !isItemValid(slot, stack)) return stack;
                ItemStack offered = withTrait(stack, null);
                ItemStack remainder = inventory.insertItem(slot, offered, simulate);
                return offered == stack ? remainder : stack.copyWithCount(remainder.getCount());
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return !extract || sealed.getAsBoolean() ? ItemStack.EMPTY
                    : copyWithTrait(inventory.extractItem(slot, amount, simulate), null);
            }
        };
    }
}
