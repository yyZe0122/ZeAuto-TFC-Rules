package local.mcmod.rules;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import net.dries007.tfc.common.items.TFCItems;
import net.dries007.tfc.common.recipes.RecipeSerializerImpl;
import net.dries007.tfc.common.recipes.HeatingRecipe;
import net.dries007.tfc.common.recipes.WeldingRecipe;
import net.dries007.tfc.common.recipes.outputs.ItemStackProvider;
import net.dries007.tfc.util.Metal;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.registries.DeferredRegister;

public abstract class PackCraftingRecipes extends ShapedRecipe {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
        DeferredRegister.create(Registries.RECIPE_SERIALIZER, "mc_mod_rules");
    private static final DeferredRegister.DataComponents COMPONENTS =
        DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, "mc_mod_rules");
    public static final Supplier<DataComponentType<ItemContainerContents>> SOURCE_ROD =
        COMPONENTS.registerComponentType("source_rod", b -> b.persistent(ItemContainerContents.CODEC)
            .networkSynchronized(ItemContainerContents.STREAM_CODEC));
    private static final Supplier<RecipeSerializer<WaterCasing>> WATER_CASING = shaped("water_casing", WaterCasing::new);
    private static final Supplier<RecipeSerializer<RidingRod>> RIDING_ROD = shaped("riding_rod", RidingRod::new);
    private static final Supplier<RecipeSerializer<ChromaticRepair>> REPAIR = SERIALIZERS.register("chromatic_repair",
        () -> new RecipeSerializerImpl<>(WeldingRecipe.CODEC.xmap(ChromaticRepair::new, recipe -> recipe),
            WeldingRecipe.STREAM_CODEC.map(ChromaticRepair::new, recipe -> recipe)));

    private static final class ChromaticRepair extends WeldingRecipe {
        ChromaticRepair(WeldingRecipe recipe) {
            super(recipe.getFirstInput(), recipe.getSecondInput(), recipe.getTier(), ItemStackProvider.of(recipe.getResultItem(null)), Behavior.IGNORE);
        }
        private ItemStack equipment(Inventory input) {
            return input.getMain().is(IndustrialMaterials.CHROMATIC.ingot) ? input.getSecondary() : input.getMain();
        }
        private int repairUnits(ItemStack gear) {
            var heating = HeatingRecipe.getRecipe(gear);
            return heating == null ? 0 : heating.getDisplayOutputFluid().getAmount();
        }
        @Override public boolean matches(Inventory input) {
            var gear = equipment(input);
            return super.matches(input) && gear.isDamaged() && repairUnits(gear) > 0;
        }
        @Override public ItemStack assemble(Inventory input) {
            var gear = equipment(input).copyWithCount(1);
            int units = repairUnits(gear);
            if (units <= 0) return ItemStack.EMPTY;
            gear.setDamageValue(Math.max(0, gear.getDamageValue() - gear.getMaxDamage() * 100 / units));
            return gear;
        }
        @Override public RecipeSerializer<?> getSerializer() { return REPAIR.get(); }
    }

    // Both recipes use the vanilla pattern, result, and network representation.
    private PackCraftingRecipes(ShapedRecipe recipe) {
        super(recipe.getGroup(), recipe.category(), recipe.pattern, recipe.getResultItem(null), recipe.showNotification());
    }

    private static <R extends ShapedRecipe> Supplier<RecipeSerializer<R>> shaped(String name, Function<ShapedRecipe, R> factory) {
        return SERIALIZERS.register(name, () -> new RecipeSerializerImpl<>(
            ShapedRecipe.Serializer.CODEC.xmap(factory, recipe -> recipe),
            ShapedRecipe.Serializer.STREAM_CODEC.map(factory, recipe -> recipe)));
    }

    static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        SERIALIZERS.register(modBus);
    }

    public static Item copperRod() {
        return TFCItems.METAL_ITEMS.get(Metal.COPPER).get(Metal.ItemType.FISHING_ROD).get();
    }

    public static final class WaterCasing extends PackCraftingRecipes {
        // The left and right cells of the middle row, including when mirrored.
        private static final int[] WATER_SLOTS = {3, 5};

        private WaterCasing(ShapedRecipe recipe) { super(recipe); }

        private static ItemStack drainWater(ItemStack stack, FluidAction action) {
            var tank = stack.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM);
            if (tank == null) return ItemStack.EMPTY;
            var drained = tank.drain(FluidType.BUCKET_VOLUME, action);
            return drained.is(Fluids.WATER) && drained.getAmount() == FluidType.BUCKET_VOLUME
                ? tank.getContainer() : ItemStack.EMPTY;
        }

        @Override
        public boolean matches(CraftingInput input, Level level) {
            if (!super.matches(input, level)) return false;
            for (int slot : WATER_SLOTS)
                if (drainWater(input.getItem(slot), FluidAction.SIMULATE).isEmpty()) return false;
            return true;
        }

        @Override
        public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
            var remainders = super.getRemainingItems(input);
            for (int slot : WATER_SLOTS)
                remainders.set(slot, drainWater(input.getItem(slot), FluidAction.EXECUTE));
            return remainders;
        }

        @Override
        public RecipeSerializer<?> getSerializer() { return WATER_CASING.get(); }
    }

    private static final class RidingRod extends PackCraftingRecipes {
        private RidingRod(ShapedRecipe recipe) { super(recipe); }

        @Override
        public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
            var control = super.assemble(input, registries);
            for (var stack : input.items()) {
                if (stack.is(copperRod())) {
                    control.set(SOURCE_ROD.get(), ItemContainerContents.fromItems(List.of(stack.copyWithCount(1))));
                    break;
                }
            }
            return control;
        }

        @Override
        public RecipeSerializer<?> getSerializer() { return RIDING_ROD.get(); }
    }
}
