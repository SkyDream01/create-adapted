package com.simibubi.create.foundation.item;

import net.minecraft.world.item.ItemStack;

/** Internal slot view used by Create's machine and mounted inventories. */
public interface IItemHandler {
	int getSlots();
	ItemStack getStackInSlot(int slot);
	ItemStack insertItem(int slot, ItemStack stack, boolean simulate);
	ItemStack extractItem(int slot, int amount, boolean simulate);
	int getSlotLimit(int slot);
	boolean isItemValid(int slot, ItemStack stack);
}
