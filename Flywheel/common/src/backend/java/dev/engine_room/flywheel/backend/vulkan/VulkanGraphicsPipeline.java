package dev.engine_room.flywheel.backend.vulkan;

import static org.lwjgl.vulkan.VK10.*;

import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkGraphicsPipelineCreateInfo;
import org.lwjgl.vulkan.VkPipelineColorBlendAttachmentState;
import org.lwjgl.vulkan.VkPipelineColorBlendStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineDepthStencilStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineDynamicStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineInputAssemblyStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineMultisampleStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineRasterizationStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineRenderingCreateInfo;
import org.lwjgl.vulkan.VkPipelineShaderStageCreateInfo;
import org.lwjgl.vulkan.VkPipelineViewportStateCreateInfo;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.backend.vulkan.VulkanConst;

import dev.engine_room.flywheel.api.material.Material;

final class VulkanGraphicsPipeline {
	private VulkanGraphicsPipeline() {
	}

	static long create(RenderTarget target, VkDevice device, long layout, Material material,
			long vertexShader, long fragmentShader, int vertexAttributeCount) {
		try (var stack = MemoryStack.stackPush()) {
			var main = stack.UTF8("main");
			var stages = VkPipelineShaderStageCreateInfo.calloc(2, stack);
			stages.get(0).sType$Default().stage(VK_SHADER_STAGE_VERTEX_BIT).module(vertexShader).pName(main);
			stages.get(1).sType$Default().stage(VK_SHADER_STAGE_FRAGMENT_BIT).module(fragmentShader).pName(main);
			var vertexInput = VulkanVertexInput.create(stack, vertexAttributeCount);
			var assembly = VkPipelineInputAssemblyStateCreateInfo.calloc(stack).sType$Default().topology(VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST);
			var viewport = VkPipelineViewportStateCreateInfo.calloc(stack).sType$Default().viewportCount(1).scissorCount(1);
			var raster = VkPipelineRasterizationStateCreateInfo.calloc(stack).sType$Default().polygonMode(VK_POLYGON_MODE_FILL).lineWidth(1);
			var samples = VkPipelineMultisampleStateCreateInfo.calloc(stack).sType$Default().rasterizationSamples(VK_SAMPLE_COUNT_1_BIT);
			var depth = VkPipelineDepthStencilStateCreateInfo.calloc(stack).sType$Default();
			var blendAttachment = VkPipelineColorBlendAttachmentState.calloc(1, stack);
			VulkanMaterialState.apply(material, raster, depth, blendAttachment.get(0));
			var blend = VkPipelineColorBlendStateCreateInfo.calloc(stack).sType$Default().pAttachments(blendAttachment);
			var dynamic = VkPipelineDynamicStateCreateInfo.calloc(stack).sType$Default().pDynamicStates(stack.ints(VK_DYNAMIC_STATE_VIEWPORT, VK_DYNAMIC_STATE_SCISSOR));
			var depthFormat = target.getDepthTexture().getFormat();
			var rendering = VkPipelineRenderingCreateInfo.calloc(stack).sType$Default()
					.pColorAttachmentFormats(stack.ints(VulkanConst.toVk(target.getColorTexture().getFormat())))
					.depthAttachmentFormat(VulkanConst.toVk(depthFormat));
			if (depthFormat.hasStencilAspect()) {
				rendering.stencilAttachmentFormat(VulkanConst.toVk(depthFormat));
			}
			var info = VkGraphicsPipelineCreateInfo.calloc(1, stack).sType$Default().pNext(rendering.address()).pStages(stages)
					.pVertexInputState(vertexInput).pInputAssemblyState(assembly).pViewportState(viewport)
					.pRasterizationState(raster).pMultisampleState(samples).pDepthStencilState(depth)
					.pColorBlendState(blend).pDynamicState(dynamic).layout(layout);
			var handle = stack.mallocLong(1);
			VulkanShader.check(vkCreateGraphicsPipelines(device, VK_NULL_HANDLE, info, null, handle), "create Flywheel graphics pipeline");
			return handle.get(0);
		}
	}
}
