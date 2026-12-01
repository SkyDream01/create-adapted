package com.simibubi.create.foundation.fluid;

import net.neoforged.neoforge.fluids.FluidStack;

public interface IFluidTank extends IFluidHandler {
	FluidStack getFluid();
	int getFluidAmount();
	int getCapacity();
	boolean isFluidValid(FluidStack stack);
}
