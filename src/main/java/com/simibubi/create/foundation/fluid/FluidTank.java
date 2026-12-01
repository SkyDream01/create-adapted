package com.simibubi.create.foundation.fluid;

import java.util.Objects;
import java.util.function.Predicate;

import net.neoforged.neoforge.fluids.FluidStack;

public class FluidTank implements IFluidTank {
	protected FluidStack fluid = FluidStack.EMPTY;
	protected int capacity;
	protected Predicate<FluidStack> validator;

	public FluidTank(int capacity) {
		this(capacity, stack -> true);
	}

	public FluidTank(int capacity, Predicate<FluidStack> validator) {
		this.capacity = capacity;
		this.validator = Objects.requireNonNull(validator);
	}

	public FluidTank setCapacity(int capacity) {
		this.capacity = capacity;
		return this;
	}

	public FluidTank setValidator(Predicate<FluidStack> validator) {
		this.validator = Objects.requireNonNull(validator);
		return this;
	}

	@Override
	public FluidStack getFluid() {
		return fluid;
	}

	@Override
	public int getFluidAmount() {
		return getFluid().getAmount();
	}

	@Override
	public int getCapacity() {
		return capacity;
	}

	public int getSpace() {
		return Math.max(0, capacity - getFluidAmount());
	}

	public boolean isEmpty() {
		return getFluid().isEmpty();
	}

	public void setFluid(FluidStack stack) {
		fluid = Objects.requireNonNull(stack);
	}

	@Override
	public int getTanks() {
		return 1;
	}

	@Override
	public FluidStack getFluidInTank(int tank) {
		return tank == 0 ? getFluid() : FluidStack.EMPTY;
	}

	@Override
	public int getTankCapacity(int tank) {
		return tank == 0 ? getCapacity() : 0;
	}

	@Override
	public boolean isFluidValid(int tank, FluidStack stack) {
		return tank == 0 && isFluidValid(stack);
	}

	@Override
	public boolean isFluidValid(FluidStack stack) {
		return validator.test(stack);
	}

	@Override
	public int fill(FluidStack stack, FluidAction action) {
		if (stack.isEmpty() || !isFluidValid(stack)
			|| !fluid.isEmpty() && !FluidStack.isSameFluidSameComponents(fluid, stack))
			return 0;
		int amount = Math.min(stack.getAmount(), getSpace());
		if (action.execute() && amount > 0) {
			fluid = stack.copyWithAmount(fluid.getAmount() + amount);
			onContentsChanged();
		}
		return amount;
	}

	@Override
	public FluidStack drain(FluidStack stack, FluidAction action) {
		if (stack.isEmpty() || !FluidStack.isSameFluidSameComponents(fluid, stack))
			return FluidStack.EMPTY;
		return drain(stack.getAmount(), action);
	}

	@Override
	public FluidStack drain(int amount, FluidAction action) {
		int extracted = Math.min(amount, fluid.getAmount());
		if (extracted <= 0)
			return FluidStack.EMPTY;
		FluidStack drained = fluid.copyWithAmount(extracted);
		if (action.execute()) {
			fluid = fluid.copyWithAmount(fluid.getAmount() - extracted);
			onContentsChanged();
		}
		return drained;
	}

	protected void onContentsChanged() {}
}
