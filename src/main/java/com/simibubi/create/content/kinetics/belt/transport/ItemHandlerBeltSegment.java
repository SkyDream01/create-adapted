package com.simibubi.create.content.kinetics.belt.transport;

import com.simibubi.create.foundation.item.ItemHelper;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import com.simibubi.create.foundation.item.IItemHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

public class ItemHandlerBeltSegment implements IItemHandler {
	private final BeltInventory beltInventory;
	int offset;

	public ItemHandlerBeltSegment(BeltInventory beltInventory, int offset) {
		this.beltInventory = beltInventory;
		this.offset = offset;
	}

	@Override
	public int getSlots() {
		return 1;
	}

	@Override
	public ItemStack getStackInSlot(int slot) {
		TransportedItemStack stackAtOffset = this.beltInventory.getStackAtOffset(offset);
		if (stackAtOffset == null)
			return ItemStack.EMPTY;
		return stackAtOffset.stack;
	}

	@Override
	public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
		return insertItem(slot, stack, simulate, null);
	}

	public ItemStack insertItem(int slot, ItemStack stack, boolean simulate, TransactionContext transaction) {
		if (this.beltInventory.canInsertAt(offset)) {
			ItemStack remainder = ItemHelper.limitCountToMaxStackSize(stack, simulate);
			if (!simulate) {
				if (transaction != null)
					beltInventory.updateTransferSnapshots(transaction);
				TransportedItemStack newStack = new TransportedItemStack(stack);
				newStack.insertedAt = offset;
				newStack.beltPosition = offset + .5f + (beltInventory.beltMovementPositive ? -1 : 1) / 16f;
				newStack.prevBeltPosition = newStack.beltPosition;
				this.beltInventory.addItem(newStack);
				if (transaction == null)
					beltInventory.belt.notifyUpdate();
			}
			return remainder;
		}
		return stack;
	}

	@Override
	public ItemStack extractItem(int slot, int amount, boolean simulate) {
		return extractItem(slot, amount, simulate, null);
	}

	public ItemStack extractItem(int slot, int amount, boolean simulate, TransactionContext transaction) {
		TransportedItemStack transported = this.beltInventory.getStackAtOffset(offset);
		if (transported == null)
			return ItemStack.EMPTY;

		amount = Math.min(amount, transported.stack.getCount());
		if (!simulate && transaction != null)
			beltInventory.updateTransferSnapshots(transaction);
		ItemStack extracted = simulate ? transported.stack.copy()
			.split(amount) : transported.stack.split(amount);
		if (!simulate) {
			if (transported.stack.isEmpty())
				beltInventory.toRemove.add(transported);
			else if (transaction == null)
				beltInventory.belt.notifyUpdate();
		}

		return extracted;
	}

	@Override
	public int getSlotLimit(int slot) {
		return Item.ABSOLUTE_MAX_STACK_SIZE;
	}

	@Override
	public boolean isItemValid(int slot, ItemStack stack) {
		return true;
	}
}
