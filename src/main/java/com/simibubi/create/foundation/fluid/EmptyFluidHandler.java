package com.simibubi.create.foundation.fluid;

import net.neoforged.neoforge.fluids.FluidStack;

public enum EmptyFluidHandler implements IFluidHandler {
	INSTANCE;

	@Override
	public int getTanks() {
		return 0;
	}

	@Override
	public FluidStack getFluidInTank(int tank) {
		return FluidStack.EMPTY;
	}

	@Override
	public int getTankCapacity(int tank) {
		return 0;
	}

	@Override
	public boolean isFluidValid(int tank, FluidStack stack) {
		return false;
	}

	@Override
	public int fill(FluidStack stack, FluidAction action) {
		return 0;
	}

	@Override
	public FluidStack drain(FluidStack stack, FluidAction action) {
		return FluidStack.EMPTY;
	}

	@Override
	public FluidStack drain(int amount, FluidAction action) {
		return FluidStack.EMPTY;
	}
}
