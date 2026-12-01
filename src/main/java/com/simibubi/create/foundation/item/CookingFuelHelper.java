package com.simibubi.create.foundation.item;

import java.util.Optional;

import com.simibubi.create.Create;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.context.ContextKeySet;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.phys.Vec3;

public final class CookingFuelHelper {
	private static final ContextKeySet PARAMETERS = new ContextKeySet.Builder()
		.required(LootContextParams.ORIGIN).required(LootContextParams.TOOL).build();

	private CookingFuelHelper() {}

	public static ResourceKey<ContextIntProvider> key(int ticks) {
		return ResourceKey.create(Registries.CONTEXT_INT_PROVIDER, Create.asResource("fuel/" + ticks));
	}

	public static int burnDuration(Level level, BlockPos pos, ItemStack stack) {
		if (!(level instanceof ServerLevel server) || !stack.has(DataComponents.COOKING_FUEL))
			return 0;
		LootParams params = new LootParams.Builder(server)
			.withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
			.withParameter(LootContextParams.TOOL, stack)
			.create(PARAMETERS);
		return ResolvableInt.getFromItem(stack, DataComponents.COOKING_FUEL, CookingFuel::burnTime,
			new LootContext.Builder(params).create(Optional.empty()), 0);
	}
}
