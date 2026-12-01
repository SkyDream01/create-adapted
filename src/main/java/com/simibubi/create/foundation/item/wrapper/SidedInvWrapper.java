package com.simibubi.create.foundation.item.wrapper;

import net.minecraft.core.Direction;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;

public class SidedInvWrapper extends InvWrapper {
	private final WorldlyContainer sidedInventory;
	private final Direction side;

	public SidedInvWrapper(WorldlyContainer inventory, Direction side) {
		super(inventory);
		sidedInventory = inventory;
		this.side = side;
	}

	@Override
	public int getSlots() {
		return sidedInventory.getSlotsForFace(side).length;
	}

	@Override
	protected int containerSlot(int slot) {
		return sidedInventory.getSlotsForFace(side)[slot];
	}

	@Override
	public boolean isItemValid(int slot, ItemStack stack) {
		return super.isItemValid(slot, stack)
			&& sidedInventory.canPlaceItemThroughFace(containerSlot(slot), stack, side);
	}

	@Override
	protected boolean canExtract(int slot, ItemStack stack) {
		return sidedInventory.canTakeItemThroughFace(containerSlot(slot), stack, side);
	}
}
