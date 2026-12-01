package com.simibubi.create.foundation.block;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class LogStripping {
	private LogStripping() {}

	@Nullable
	public static BlockState strippedState(BlockState state) {
		var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
		if (id == null || id.getPath().startsWith("stripped_"))
			return null;
		return BuiltInRegistries.BLOCK.get(id.withPrefix("stripped_"))
			.map(Holder::value).map(Block::defaultBlockState).orElse(null);
	}
}
