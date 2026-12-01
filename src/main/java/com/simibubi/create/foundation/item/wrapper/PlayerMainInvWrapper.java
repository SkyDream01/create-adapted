package com.simibubi.create.foundation.item.wrapper;

import net.minecraft.world.entity.player.Inventory;

public class PlayerMainInvWrapper extends InvWrapper {
	public PlayerMainInvWrapper(Inventory inventory) {
		super(inventory);
	}

	@Override
	public int getSlots() {
		return Inventory.INVENTORY_SIZE;
	}
}
