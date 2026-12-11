package com.simibubi.create.foundation.mixin.client;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.device.GpuDevice;

import net.neoforged.neoforge.client.loading.earlydisplay.RenderPearlRenderBackend;

@Mixin(value = RenderPearlRenderBackend.class, remap = false)
abstract class RenderPearlEarlyDisplayMixin {
	@Unique
	private List<GpuBuffer> create$ownedBuffers;

	@WrapOperation(method = "createBuffer(Ljava/lang/String;Ljava/util/Set;J)Lnet/neoforged/fml/earlydisplay/render/backend/ELSBuffer;",
			at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuDevice;createBuffer(Ljava/util/function/Supplier;IJ)Lcom/mojang/renderpearl/api/buffers/GpuBuffer;"))
	private GpuBuffer create$trackSizedBuffer(GpuDevice device, Supplier<String> label, int usage, long size, Operation<GpuBuffer> allocate) {
		return create$trackBuffer(allocate.call(device, label, usage, size));
	}

	@WrapOperation(method = "createBuffer(Ljava/lang/String;Ljava/util/Set;Ljava/nio/ByteBuffer;)Lnet/neoforged/fml/earlydisplay/render/backend/ELSBuffer;",
			at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/device/GpuDevice;createBuffer(Ljava/util/function/Supplier;ILjava/nio/ByteBuffer;)Lcom/mojang/renderpearl/api/buffers/GpuBuffer;"))
	private GpuBuffer create$trackInitializedBuffer(GpuDevice device, Supplier<String> label, int usage, ByteBuffer data, Operation<GpuBuffer> allocate) {
		return create$trackBuffer(allocate.call(device, label, usage, data));
	}

	@Unique
	private GpuBuffer create$trackBuffer(GpuBuffer buffer) {
		// The base constructor allocates ScreenSize UBO through this backend before its own constructor runs.
		if (create$ownedBuffers == null) {
			create$ownedBuffers = new ArrayList<>();
		}
		create$ownedBuffers.add(buffer);
		return buffer;
	}

	@Inject(method = "close", at = @At("HEAD"))
	private void create$closeLoadingScreenBuffers(CallbackInfo ci) {
		// Only release buffers allocated by the loading screen. The game retains the device and shared index buffers.
		if (create$ownedBuffers != null) {
			for (GpuBuffer buffer : create$ownedBuffers) {
				if (!buffer.isClosed()) {
					buffer.close();
				}
			}
			create$ownedBuffers = null;
		}
	}
}
