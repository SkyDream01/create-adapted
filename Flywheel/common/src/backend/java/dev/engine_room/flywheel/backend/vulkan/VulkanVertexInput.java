package dev.engine_room.flywheel.backend.vulkan;

import static org.lwjgl.vulkan.VK10.*;

import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkPipelineVertexInputStateCreateInfo;
import org.lwjgl.vulkan.VkVertexInputAttributeDescription;
import org.lwjgl.vulkan.VkVertexInputBindingDescription;

import dev.engine_room.flywheel.backend.InternalVertex;

final class VulkanVertexInput {
	private static final int[] FORMATS = {
			VK_FORMAT_R32G32B32_SFLOAT, VK_FORMAT_R8G8B8A8_UNORM, VK_FORMAT_R32G32_SFLOAT,
			VK_FORMAT_R16G16_SINT, VK_FORMAT_R16G16_UINT, VK_FORMAT_R8G8B8A8_SNORM
	};

	private VulkanVertexInput() {
	}

	static VkPipelineVertexInputStateCreateInfo create(MemoryStack stack, int count) {
		var binding = VkVertexInputBindingDescription.calloc(1, stack).binding(0)
				.stride(InternalVertex.STRIDE).inputRate(VK_VERTEX_INPUT_RATE_VERTEX);
		var attributes = VkVertexInputAttributeDescription.calloc(count, stack);
		int offset = 0;
		for (int i = 0; i < count; i++) {
			attributes.get(i).location(i).binding(0).format(FORMATS[i]).offset(offset);
			offset += InternalVertex.ATTRIBUTES.get(i).byteWidth();
		}
		return VkPipelineVertexInputStateCreateInfo.calloc(stack).sType$Default()
				.pVertexBindingDescriptions(binding).pVertexAttributeDescriptions(attributes);
	}
}
