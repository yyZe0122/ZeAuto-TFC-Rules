package local.mcmod.rules;

import com.github.ysbbbbbb.kaleidoscopecookery.init.ModDataComponents;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.kinetics.crafter.MechanicalCrafterBlockEntity;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.packagePort.frogport.FrogportBlockEntity;
import local.mcmod.rules.mixin.CreateInventoryAccessor;
import local.mcmod.rules.mixin.CreateSyncedInventoryAccessor;
import local.mcmod.rules.mixin.PackagePortInventoryAccessor;
import local.mcmod.rules.mixin.TfcInventoryAccessor;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.blockentities.CharcoalForgeBlockEntity;
import net.dries007.tfc.common.component.TFCComponents;
import net.dries007.tfc.common.component.size.ItemSizeManager;
import net.dries007.tfc.common.component.size.Size;
import net.dries007.tfc.common.entities.livestock.horse.TFCChestedHorse;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.npc.InventoryCarrier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.p3pp3rf1y.sophisticatedbackpacks.backpack.wrapper.BackpackInventoryHandler;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

/** Checks the destination and stored items when inserting into a container. */
public final class NestingRules {
    private static final TagKey<Item> SMELTABLE_CONCENTRATES =
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("mc_mod", "smeltable_concentrates"));

    private NestingRules() {}

    public static boolean allowsPlayerOrCrafting(Container container) {
        return container instanceof Inventory || container instanceof CraftingContainer
            || container instanceof MechanicalCrafterBlockEntity.Inventory;
    }

    public static boolean mayPlace(Slot slot, ItemStack stack) {
        if (slot instanceof SlotItemHandler handlerSlot)
            return allowsPlayerOrCrafting(slot.container)
                || !blocksStorageInsertion(handlerSlot.getItemHandler(), handlerSlot.getSlotIndex(), stack);
        return mayPlace(slot.container, slot.getContainerSlot(), stack);
    }

    public static boolean mayPlace(Container container, int slot, ItemStack stack) {
        return allowsPlayerOrCrafting(container)
            || !blocksStorageInsertion(container instanceof IItemHandler handler ? handler : null, slot, stack);
    }

    private static boolean isBag(ItemStack stack) {
        var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals("sophisticatedbackpacks") && id.getPath().endsWith("backpack")
            || id.getNamespace().equals("kaleidoscope_cookery") && id.getPath().equals("transmutation_lunch_bag");
    }

    public static boolean isPortableStorage(ItemStack stack) {
        return isBag(stack) || stack.has(DataComponents.CONTAINER) || stack.has(DataComponents.BUNDLE_CONTENTS)
            || stack.has(TFCComponents.CONTENTS.get()) || stack.has(TFCComponents.VESSEL.get())
            || stack.has(TFCComponents.BARREL.get()) || stack.has(AllDataComponents.TOOLBOX_INVENTORY)
            || stack.has(AllDataComponents.PACKAGE_CONTENTS) || stack.has(ModDataComponents.FRUIT_BASKET_ITEMS.get());
    }

    public static boolean blocksStorageInsertion(ItemStack stack) {
        return blocksStorageInsertion(null, -1, stack);
    }

    private static boolean isForgeInput(IItemHandler destination, int slot) {
        return slot >= CharcoalForgeBlockEntity.SLOT_INPUT_MIN && slot <= CharcoalForgeBlockEntity.SLOT_INPUT_MAX
            && destination instanceof TfcInventoryAccessor inventory
            && inventory.mcmod$slotOwner() instanceof CharcoalForgeBlockEntity;
    }

    public static boolean isFrogportInventory(IItemHandler destination) {
        if (destination instanceof PackagePortInventoryAccessor port) return port.mcmod$packagePort() instanceof FrogportBlockEntity;
        // Menu slots expose SmartInventory. Animation and automation insert into its inner handler.
        if (destination instanceof CreateInventoryAccessor inventory) destination = inventory.mcmod$wrappedInventory();
        return destination instanceof CreateSyncedInventoryAccessor inventory
            && inventory.mcmod$inventoryOwner() instanceof FrogportBlockEntity;
    }

    public static boolean blocksStorageInsertion(IItemHandler destination, int slot, ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (VesselPreservation.isMetalVessel(stack)) return true;
        // Curios validates worn equipment against its slot type. The handler is the wearer's inventory.
        if (destination instanceof IDynamicStackHandler) return false;
        if (isBag(stack)) return true;
        boolean backpack = destination instanceof BackpackInventoryHandler;
        if (backpack && !ItemSizeManager.get(stack).getSize(stack).isEqualOrSmallerThan(Size.VERY_LARGE)) return true;
        if (hasItems(stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY))) return true;
        var bundle = stack.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null && !bundle.isEmpty()) return true;
        var contents = stack.get(TFCComponents.CONTENTS.get());
        if (contents != null && contents.contents().stream().anyMatch(item -> !item.isEmpty())) return true;
        var vessel = stack.get(TFCComponents.VESSEL.get());
        if (vessel != null) {
            boolean allowOre = stack.is(TFCTags.Items.FIRED_VESSELS) && (backpack || isForgeInput(destination, slot));
            for (ItemStack item : vessel.itemContent()) {
                if (!item.isEmpty() && !(allowOre && isOrePiece(item))) return true;
            }
        }
        var barrel = stack.get(TFCComponents.BARREL.get());
        if (barrel != null && barrel.itemContent().stream().anyMatch(item -> !item.isEmpty())) return true;
        var toolbox = stack.get(AllDataComponents.TOOLBOX_INVENTORY);
        if (toolbox != null && hasItems(toolbox)) return true;
        if (hasItems(stack.getOrDefault(AllDataComponents.PACKAGE_CONTENTS, ItemContainerContents.EMPTY))
                && !(PackageItem.isPackage(stack) && (isFrogportInventory(destination) || destination instanceof FrogportForwardingBuffer))) return true;
        var basket = stack.get(ModDataComponents.FRUIT_BASKET_ITEMS.get());
        return basket != null && hasItems(basket.items());
    }

    private static boolean isOrePiece(ItemStack stack) {
        return stack.is(TFCTags.Items.ORE_PIECES) || stack.is(TFCTags.Items.SMALL_ORE_PIECES) || stack.is(SMELTABLE_CONCENTRATES);
    }

    public static boolean isOreVessel(ItemStack stack) {
        if (!stack.is(TFCTags.Items.FIRED_VESSELS)) return false;
        var vessel = stack.get(TFCComponents.VESSEL.get());
        if (vessel == null) return false;
        boolean containsOre = false;
        for (var item : vessel.itemContent()) {
            if (item.isEmpty()) continue;
            if (!isOrePiece(item)) return false;
            containsOre = true;
        }
        return containsOre;
    }

    private static boolean hasItems(ItemContainerContents contents) {
        return contents != ItemContainerContents.EMPTY && contents.nonEmptyItems().iterator().hasNext();
    }

    public static boolean hasAnimalCargo(LivingEntity animal) {
        if (animal instanceof Container || animal instanceof InventoryCarrier carrier && !carrier.getInventory().isEmpty())
            return true;
        if (animal instanceof AbstractHorse horse && (horse.isSaddled() || !horse.getInventory().isEmpty())) return true;
        if (animal instanceof AbstractChestedHorse horse && horse.hasChest()) return true;
        // TFC stores a mounted barrel in the same field as a chest, but hasChest() only recognizes wooden chests.
        if (animal instanceof TFCChestedHorse horse && !horse.getChestItem().isEmpty()) return true;
        for (ItemStack equipped : animal.getAllSlots()) { // Includes Mob's separate body armor slot.
            if (!equipped.isEmpty()) return true;
        }
        if (hasItems(animal.getCapability(Capabilities.ItemHandler.ENTITY))
                || hasItems(animal.getCapability(Capabilities.ItemHandler.ENTITY_AUTOMATION, null))) return true;
        for (Direction face : Direction.values()) {
            if (hasItems(animal.getCapability(Capabilities.ItemHandler.ENTITY_AUTOMATION, face))) return true;
        }
        return CuriosApi.getCuriosInventory(animal).stream().flatMap(curios -> curios.getCurios().values().stream())
            .anyMatch(slot -> hasItems(slot.getStacks()) || hasItems(slot.getCosmeticStacks()));
    }

    private static boolean hasItems(IItemHandler inventory) {
        if (inventory == null) return false;
        for (int i = 0; i < inventory.getSlots(); i++) {
            if (!inventory.getStackInSlot(i).isEmpty()) return true;
        }
        return false;
    }
}
