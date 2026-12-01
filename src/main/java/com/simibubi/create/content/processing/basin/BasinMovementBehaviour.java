package com.simibubi.create.content.processing.basin;

import java.util.HashMap;
import java.util.Map;

import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;

import com.simibubi.create.foundation.item.ItemStackHandler;

import net.minecraft.core.Direction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public class BasinMovementBehaviour implements MovementBehaviour {

	public Map<String, ItemStackHandler> getOrReadInventory(MovementContext context) {
		Map<String, ItemStackHandler> map = new HashMap<>();
		map.put("InputItems", new ItemStackHandler(9));
		map.put("OutputItems", new ItemStackHandler(9));
		if (context.blockEntityData != null)
			map.forEach((key, handler) -> handler.deserializeNBT(context.world.registryAccess(),
				context.blockEntityData.getCompoundOrEmpty(key)));
		return map;
	}

	@Override
	public void tick(MovementContext context) {
		if (context.position == null || context.blockEntityData == null || Boolean.FALSE.equals(context.temporaryData))
			return;
		Vec3 facing = context.rotation.apply(new Vec3(0, 1, 0)).normalize();
		if (Direction.getApproximateNearest(facing) != Direction.DOWN)
			return;

		boolean emptied = true;
		boolean client = context.world.isClientSide();
		for (var entry : getOrReadInventory(context).entrySet()) {
			ItemStackHandler inventory = entry.getValue();
			for (int slot = 0; slot < inventory.getSlots(); slot++) {
				ItemStack stack = inventory.getStackInSlot(slot);
				if (stack.isEmpty())
					continue;
				if (!client) {
					ItemEntity drop = new ItemEntity(context.world, context.position.x, context.position.y, context.position.z, stack);
					drop.setDeltaMovement(facing.scale(.05));
					if (!context.world.addFreshEntity(drop)) {
						emptied = false;
						continue;
					}
				}
				inventory.setStackInSlot(slot, ItemStack.EMPTY);
			}
			context.blockEntityData.put(entry.getKey(), inventory.serializeNBT(context.world.registryAccess()));
		}
		if (client && context.contraption.getBlockEntityClientSide(context.localPos) instanceof BasinBlockEntity basin)
			basin.readOnlyItems(context.blockEntityData, context.world.registryAccess());
		if (emptied)
			context.temporaryData = false;
	}

}
