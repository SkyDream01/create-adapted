package com.simibubi.create.foundation.mixin;

import java.util.Optional;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.simibubi.create.Create;
import com.simibubi.create.infrastructure.gametest.CreateGameTests;

import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.TestInstanceBlockEntity;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;

@Mixin(TestInstanceBlockEntity.class)
abstract class TestInstanceBlockEntityMixin {
	@Shadow
	public abstract AABB getStructureBounds();

	@Shadow
	private Optional<Holder.Reference<GameTestInstance>> getTestHolder() {
		throw new AssertionError();
	}

	@Inject(method = "placeStructure(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;)V", at = @At("RETURN"))
	private void create$reconnectFixtureKinetics(ServerLevel level, StructureTemplate template, CallbackInfo ci) {
		getTestHolder().filter(test -> test.key().identifier().getNamespace().equals(Create.ID))
			.ifPresent(test -> CreateGameTests.reconnectFixtureKinetics(level, getStructureBounds()));
	}
}
