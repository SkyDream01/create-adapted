package com.simibubi.create.foundation.item;

import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

public final class ItemHandlerHelper {
	private ItemHandlerHelper() {}

	public static ItemStack insertItem(IItemHandler inventory, ItemStack stack, boolean simulate) {
		for (int slot = 0; slot < inventory.getSlots() && !stack.isEmpty(); slot++)
			stack = inventory.insertItem(slot, stack, simulate);
		return stack;
	}

	public static ItemStack insertItemStacked(IItemHandler inventory, ItemStack stack, boolean simulate) {
		for (int slot = 0; slot < inventory.getSlots() && !stack.isEmpty(); slot++) {
			ItemStack current = inventory.getStackInSlot(slot);
			if (!current.isEmpty() && ItemStack.isSameItemSameComponents(current, stack))
				stack = inventory.insertItem(slot, stack, simulate);
		}
		for (int slot = 0; slot < inventory.getSlots() && !stack.isEmpty(); slot++)
			if (inventory.getStackInSlot(slot).isEmpty())
				stack = inventory.insertItem(slot, stack, simulate);
		return stack;
	}

	public static int calcRedstoneFromInventory(IItemHandler inventory) {
		if (inventory == null || inventory.getSlots() == 0)
			return 0;
		float fullness = 0;
		for (int slot = 0; slot < inventory.getSlots(); slot++) {
			ItemStack stack = inventory.getStackInSlot(slot);
			if (!stack.isEmpty()) {
				int capacity = Math.min(inventory.getSlotLimit(slot), stack.getMaxStackSize());
				if (capacity > 0)
					fullness += Math.min(1, (float) stack.getCount() / capacity);
			}
		}
		return fullness == 0 ? 0 : 1 + Mth.floor(14 * fullness / inventory.getSlots());
	}
}
