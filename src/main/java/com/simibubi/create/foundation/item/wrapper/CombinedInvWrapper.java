package com.simibubi.create.foundation.item.wrapper;

import com.simibubi.create.foundation.item.IItemHandlerModifiable;
import net.minecraft.world.item.ItemStack;

public class CombinedInvWrapper implements IItemHandlerModifiable {
	protected final IItemHandlerModifiable[] itemHandler;
	private final int[] endSlots;
	private final int totalSlots;

	public CombinedInvWrapper(IItemHandlerModifiable... itemHandler) {
		this.itemHandler = itemHandler.clone();
		endSlots = new int[itemHandler.length];
		int total = 0;
		for (int i = 0; i < itemHandler.length; i++) {
			total += itemHandler[i].getSlots();
			endSlots[i] = total;
		}
		totalSlots = total;
	}

	protected int getIndexForSlot(int slot) {
		if (slot < 0 || slot >= totalSlots)
			return -1;
		for (int i = 0; i < endSlots.length; i++)
			if (slot < endSlots[i])
				return i;
		return -1;
	}

	protected IItemHandlerModifiable getHandlerFromIndex(int index) {
		return index < 0 ? EmptyItemHandler.INSTANCE : itemHandler[index];
	}

	protected int getSlotFromIndex(int slot, int handler) {
		return handler == 0 ? slot : slot - endSlots[handler - 1];
	}

	@Override
	public int getSlots() {
		return totalSlots;
	}

	@Override
	public ItemStack getStackInSlot(int slot) {
		int index = getIndexForSlot(slot);
		return index < 0 ? ItemStack.EMPTY : itemHandler[index].getStackInSlot(getSlotFromIndex(slot, index));
	}

	@Override
	public void setStackInSlot(int slot, ItemStack stack) {
		int index = getIndexForSlot(slot);
		if (index >= 0)
			itemHandler[index].setStackInSlot(getSlotFromIndex(slot, index), stack);
	}

	@Override
	public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
		int index = getIndexForSlot(slot);
		return index < 0 ? stack : itemHandler[index].insertItem(getSlotFromIndex(slot, index), stack, simulate);
	}

	@Override
	public ItemStack extractItem(int slot, int amount, boolean simulate) {
		int index = getIndexForSlot(slot);
		return index < 0 ? ItemStack.EMPTY : itemHandler[index].extractItem(getSlotFromIndex(slot, index), amount, simulate);
	}

	@Override
	public int getSlotLimit(int slot) {
		int index = getIndexForSlot(slot);
		return index < 0 ? 0 : itemHandler[index].getSlotLimit(getSlotFromIndex(slot, index));
	}

	@Override
	public boolean isItemValid(int slot, ItemStack stack) {
		int index = getIndexForSlot(slot);
		return index >= 0 && itemHandler[index].isItemValid(getSlotFromIndex(slot, index), stack);
	}
}
