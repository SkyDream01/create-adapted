package com.simibubi.create.foundation.item.wrapper;

import com.simibubi.create.foundation.blockEntity.ItemHandlerContainer;
import com.simibubi.create.foundation.item.IItemHandlerModifiable;
import net.minecraft.world.item.crafting.RecipeInput;

public class RecipeWrapper extends ItemHandlerContainer implements RecipeInput {
	public RecipeWrapper(IItemHandlerModifiable inventory) {
		super(inventory);
	}

	@Override
	public int size() {
		return getContainerSize();
	}
}
