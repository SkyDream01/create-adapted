package dev.engine_room.flywheel.impl.mixin.neoforge;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;

import dev.engine_room.flywheel.backend.vulkan.VulkanFrame;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;

@Mixin(LevelRenderer.class)
abstract class VulkanLevelRendererMixin {
	@WrapOperation(method = "lambda$addMainPass$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;executeSolid(Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
	private void flywheel$drawAfterOpaque(LevelRenderer renderer, ChunkSectionsToRender sections, FeatureRenderDispatcher.PreparedFrame features, RenderPass pass, Operation<Void> drawOpaque, @Local RenderTarget mainTarget, @Share("flywheelSplitPass") LocalBooleanRef splitPass) {
		drawOpaque.call(renderer, sections, features, pass);
		var work = VulkanFrame.takeNextDraw();
		if (work != null) {
			pass.close();
			splitPass.set(true);
			VulkanFrame.draw(mainTarget, work);
		}
	}

	@WrapOperation(method = "lambda$addMainPass$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/LevelRenderer;executeClassicTransparency(Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;Lcom/mojang/renderpearl/api/commands/RenderPass;)V"))
	private void flywheel$resumeClassicTransparency(LevelRenderer renderer, ChunkSectionsToRender sections, FeatureRenderDispatcher.PreparedFrame features, RenderPass pass, Operation<Void> drawTransparency, @Local RenderTarget mainTarget, @Share("flywheelSplitPass") LocalBooleanRef splitPass) {
		if (!splitPass.get()) {
			drawTransparency.call(renderer, sections, features, pass);
			return;
		}
		// Minecraft closes the original pass again on leaving its try block; that close is idempotent.
		try (var resumed = VulkanFrame.openLoadPass(() -> "translucent after Flywheel", mainTarget)) {
			RenderSystem.bindDefaultUniforms(resumed);
			drawTransparency.call(renderer, sections, features, resumed);
		}
	}
}
