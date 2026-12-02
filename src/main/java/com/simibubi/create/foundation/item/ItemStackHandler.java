package com.simibubi.create.foundation.item;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** ItemStack-backed storage for machines whose external capabilities use resource handlers. */
public class ItemStackHandler implements IItemHandlerModifiable {
	protected NonNullList<ItemStack> stacks;

	public ItemStackHandler() {
		this(1);
	}

	public ItemStackHandler(int size) {
		this(NonNullList.withSize(size, ItemStack.EMPTY));
	}

	public ItemStackHandler(NonNullList<ItemStack> stacks) {
		this.stacks = stacks;
	}

	public void setSize(int size) {
		stacks = NonNullList.withSize(size, ItemStack.EMPTY);
	}

	@Override
	public int getSlots() {
		return stacks.size();
	}

	@Override
	public ItemStack getStackInSlot(int slot) {
		return stacks.get(slot);
	}

	@Override
	public void setStackInSlot(int slot, ItemStack stack) {
		stacks.set(slot, stack);
		onContentsChanged(slot);
	}

	@Override
	public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
		if (stack.isEmpty() || !isItemValid(slot, stack))
			return stack;
		ItemStack existing = getStackInSlot(slot);
		if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, stack))
			return stack;
		int inserted = Math.min(stack.getCount(), getStackLimit(slot, stack) - existing.getCount());
		if (inserted <= 0)
			return stack;
		if (!simulate)
			setStackInSlot(slot, stack.copyWithCount(existing.getCount() + inserted));
		return stack.copyWithCount(stack.getCount() - inserted);
	}

	@Override
	public ItemStack extractItem(int slot, int amount, boolean simulate) {
		if (amount <= 0)
			return ItemStack.EMPTY;
		ItemStack existing = getStackInSlot(slot);
		if (existing.isEmpty())
			return ItemStack.EMPTY;
		int extracted = Math.min(Math.min(existing.getMaxStackSize(), existing.getCount()), amount);
		ItemStack result = existing.copyWithCount(extracted);
		if (!simulate)
			setStackInSlot(slot, existing.copyWithCount(existing.getCount() - extracted));
		return result;
	}

	@Override
	public int getSlotLimit(int slot) {
		return Item.ABSOLUTE_MAX_STACK_SIZE;
	}

	protected int getStackLimit(int slot, ItemStack stack) {
		return Math.min(getSlotLimit(slot), stack.getMaxStackSize());
	}

	@Override
	public boolean isItemValid(int slot, ItemStack stack) {
		return true;
	}

	public CompoundTag serializeNBT(HolderLookup.Provider registries) {
		var ops = registries.createSerializationContext(NbtOps.INSTANCE);
		ListTag items = new ListTag();
		for (int slot = 0; slot < getSlots(); slot++) {
			ItemStack stack = getStackInSlot(slot);
			if (stack.isEmpty())
				continue;
			CompoundTag entry = (CompoundTag) ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
			entry.putInt("Slot", slot);
			items.add(entry);
		}
		CompoundTag tag = new CompoundTag();
		tag.putInt("Size", getSlots());
		tag.put("Items", items);
		return tag;
	}

	public void deserializeNBT(HolderLookup.Provider registries, CompoundTag tag) {
		setSize(tag.getIntOr("Size", getSlots()));
		var ops = registries.createSerializationContext(NbtOps.INSTANCE);
		for (Tag item : tag.getListOrEmpty("Items")) {
			if (!(item instanceof CompoundTag entry))
				continue;
			int slot = entry.getIntOr("Slot", -1);
			if (slot >= 0 && slot < getSlots()) {
				CompoundTag stack = entry.getCompound("Stack").orElse(entry);
				stacks.set(slot, ItemStack.CODEC.parse(ops, ItemHelper.migrateLegacyStack(stack)).result().orElse(ItemStack.EMPTY));
			}
		}
		onLoad();
	}

	protected void onContentsChanged(int slot) {}

	protected void onLoad() {}
}
