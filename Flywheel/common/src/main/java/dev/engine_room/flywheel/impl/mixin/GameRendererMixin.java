package dev.engine_room.flywheel.impl.mixin;

import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.engine_room.flywheel.impl.BackendManagerImpl;
import dev.engine_room.flywheel.impl.event.LevelRenderMatrices;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
	@Inject(
		method = "extract",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extract(Lnet/minecraft/client/DeltaTracker;Lnet/minecraft/client/Camera;F)V"
		)
	)
	private void flywheel$updateShaderPackBackend(CallbackInfo ci) {
		if (BackendManagerImpl.updateBackendForShaderPack()) {
			// Chunk compilers may have omitted block entities rendered by the old backend.
			Minecraft.getInstance().levelExtractor.allChanged();
		}
	}

	// View bobbing and hurt camera motion are applied to the uploaded matrix,
	// while CameraRenderState still holds the base projection.
	@ModifyArg(
		method = "renderLevel()V",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/ProjectionMatrixBuffer;getBuffer(Lorg/joml/Matrix4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;",
			ordinal = 0
		),
		index = 0
	)
	private Matrix4f flywheel$captureLevelProjection(Matrix4f projection) {
		LevelRenderMatrices.captureProjection(projection);
		return projection;
	}
}
