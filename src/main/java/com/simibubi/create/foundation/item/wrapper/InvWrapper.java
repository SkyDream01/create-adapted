package com.simibubi.create.foundation.item.wrapper;

import com.simibubi.create.foundation.item.IItemHandlerModifiable;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

public class InvWrapper implements IItemHandlerModifiable {
	protected final Container inventory;

	public InvWrapper(Container inventory) {
		this.inventory = inventory;
	}

	@Override
	public int getSlots() {
		return inventory.getContainerSize();
	}

	protected int containerSlot(int slot) {
		return slot;
	}

	@Override
	public ItemStack getStackInSlot(int slot) {
		return inventory.getItem(containerSlot(slot));
	}

	@Override
	public void setStackInSlot(int slot, ItemStack stack) {
		inventory.setItem(containerSlot(slot), stack);
		inventory.setChanged();
	}

	@Override
	public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
		if (stack.isEmpty() || !isItemValid(slot, stack))
			return stack;
		ItemStack existing = getStackInSlot(slot);
		if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, stack))
			return stack;
		int count = Math.min(stack.getCount(), inventory.getMaxStackSize(stack) - existing.getCount());
		if (count <= 0)
			return stack;
		if (!simulate)
			setStackInSlot(slot, stack.copyWithCount(existing.getCount() + count));
		return stack.copyWithCount(stack.getCount() - count);
	}

	@Override
	public ItemStack extractItem(int slot, int amount, boolean simulate) {
		ItemStack stack = getStackInSlot(slot);
		if (amount <= 0 || stack.isEmpty() || !canExtract(slot, stack))
			return ItemStack.EMPTY;
		int count = Math.min(Math.min(amount, stack.getCount()), stack.getMaxStackSize());
		if (simulate)
			return stack.copyWithCount(count);
		ItemStack extracted = inventory.removeItem(containerSlot(slot), count);
		inventory.setChanged();
		return extracted;
	}

	protected boolean canExtract(int slot, ItemStack stack) {
		return true;
	}

	@Override
	public int getSlotLimit(int slot) {
		return inventory.getMaxStackSize();
	}

	@Override
	public boolean isItemValid(int slot, ItemStack stack) {
		return inventory.canPlaceItem(containerSlot(slot), stack);
	}
}
