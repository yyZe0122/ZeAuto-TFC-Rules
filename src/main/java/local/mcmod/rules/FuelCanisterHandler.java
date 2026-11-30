package local.mcmod.rules;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

final class FuelCanisterHandler implements IFluidHandlerItem {
    private static final int CAPACITY = 1000;
    private ItemStack container;

    FuelCanisterHandler(ItemStack container) {
        this.container = container;
    }

    @Override public ItemStack getContainer() { return container; }
    @Override public int getTanks() { return 1; }
    @Override public int getTankCapacity(int tank) { return tank == 0 ? CAPACITY : 0; }

    @Override
    public FluidStack getFluidInTank(int tank) {
        if (tank != 0 || container.getCount() != 1) return FluidStack.EMPTY;
        if (container.is(IndustrialMaterials.FURNACE_COAL_TAR_CANISTER)) {
            return new FluidStack(IndustrialMaterials.FURNACE_COAL_TAR.getSource(), CAPACITY);
        }
        if (container.is(IndustrialMaterials.SHALE_FUEL_OIL_CANISTER)) {
            return new FluidStack(IndustrialMaterials.SHALE_FUEL_OIL.getSource(), CAPACITY);
        }
        return FluidStack.EMPTY;
    }

    @Override
    public boolean isFluidValid(int tank, FluidStack resource) {
        return tank == 0 && resource.isComponentsPatchEmpty() && IndustrialMaterials.isFuelOil(resource.getFluid());
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (container.getCount() != 1 || !container.is(IndustrialMaterials.FUEL_CANISTER)
                || resource.getAmount() < CAPACITY || !isFluidValid(0, resource)) return 0;
        if (action.execute()) {
            var filledCanister = IndustrialMaterials.FURNACE_COAL_TAR.getSource().isSame(resource.getFluid())
                ? IndustrialMaterials.FURNACE_COAL_TAR_CANISTER : IndustrialMaterials.SHALE_FUEL_OIL_CANISTER;
            container = new ItemStack(filledCanister.get());
        }
        return CAPACITY;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.getAmount() < CAPACITY) return FluidStack.EMPTY;
        FluidStack contents = getFluidInTank(0);
        if (!FluidStack.isSameFluidSameComponents(contents, resource)) return FluidStack.EMPTY;
        return emptyCanister(contents, action);
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        if (maxDrain < CAPACITY) return FluidStack.EMPTY;
        return emptyCanister(getFluidInTank(0), action);
    }

    private FluidStack emptyCanister(FluidStack contents, FluidAction action) {
        if (!contents.isEmpty() && action.execute()) {
            container = new ItemStack(IndustrialMaterials.FUEL_CANISTER.get());
        }
        return contents;
    }
}
