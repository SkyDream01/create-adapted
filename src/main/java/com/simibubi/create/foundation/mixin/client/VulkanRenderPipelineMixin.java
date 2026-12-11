package com.simibubi.create.foundation.mixin.client;

import org.lwjgl.vulkan.VK10;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanRenderPipeline;

@Mixin(VulkanRenderPipeline.class)
abstract class VulkanRenderPipelineMixin {
	@Shadow @Final private VulkanDevice device;
	@Shadow @Final private long withStencilPipeline;
	@Shadow @Final private long withDepthStencilPipeline;

	@Inject(method = "destroy", at = @At("HEAD"))
	private void create$destroyStencilVariants(CallbackInfo ci) {
		// RenderPearl 26.3 creates four variants, but its deferred destroy only frees the two without stencil.
		VK10.vkDestroyPipeline(device.vkDevice(), withStencilPipeline, null);
		VK10.vkDestroyPipeline(device.vkDevice(), withDepthStencilPipeline, null);
	}
}
