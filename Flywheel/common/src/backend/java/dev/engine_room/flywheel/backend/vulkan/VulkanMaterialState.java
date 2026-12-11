package dev.engine_room.flywheel.backend.vulkan;

import static org.lwjgl.vulkan.VK10.*;

import org.lwjgl.vulkan.VkPipelineColorBlendAttachmentState;
import org.lwjgl.vulkan.VkPipelineDepthStencilStateCreateInfo;
import org.lwjgl.vulkan.VkPipelineRasterizationStateCreateInfo;

import dev.engine_room.flywheel.api.material.DepthTest;
import dev.engine_room.flywheel.api.material.Material;

final class VulkanMaterialState {
	private VulkanMaterialState() {
	}

	static void apply(Material material, VkPipelineRasterizationStateCreateInfo raster,
			VkPipelineDepthStencilStateCreateInfo depth, VkPipelineColorBlendAttachmentState blend) {
		raster.cullMode(material.backfaceCulling() ? VK_CULL_MODE_BACK_BIT : VK_CULL_MODE_NONE)
				.frontFace(VK_FRONT_FACE_CLOCKWISE)
				.depthBiasEnable(material.polygonOffset())
				.depthBiasSlopeFactor(-1).depthBiasConstantFactor(-10);

		var mask = material.writeMask();
		var depthTest = material.depthTest();
		depth.depthTestEnable(depthTest != DepthTest.OFF).depthWriteEnable(mask.depth())
				.depthCompareOp(switch (depthTest) {
					case OFF, ALWAYS -> VK_COMPARE_OP_ALWAYS;
					case NEVER -> VK_COMPARE_OP_NEVER;
					case LESS -> VK_COMPARE_OP_GREATER;
					case EQUAL -> VK_COMPARE_OP_EQUAL;
					case LEQUAL -> VK_COMPARE_OP_GREATER_OR_EQUAL;
					case GREATER -> VK_COMPARE_OP_LESS;
					case NOTEQUAL -> VK_COMPARE_OP_NOT_EQUAL;
					case GEQUAL -> VK_COMPARE_OP_LESS_OR_EQUAL;
				});

		int channels = VK_COLOR_COMPONENT_R_BIT | VK_COLOR_COMPONENT_G_BIT | VK_COLOR_COMPONENT_B_BIT | VK_COLOR_COMPONENT_A_BIT;
		blend.colorWriteMask(mask.color() ? channels : 0);
		switch (material.transparency()) {
			case OPAQUE -> blend.blendEnable(false);
			case ADDITIVE -> blend(blend, VK_BLEND_FACTOR_ONE, VK_BLEND_FACTOR_ONE, VK_BLEND_FACTOR_ONE, VK_BLEND_FACTOR_ONE);
			case LIGHTNING -> blend(blend, VK_BLEND_FACTOR_SRC_ALPHA, VK_BLEND_FACTOR_ONE, VK_BLEND_FACTOR_SRC_ALPHA, VK_BLEND_FACTOR_ONE);
			case GLINT -> blend(blend, VK_BLEND_FACTOR_SRC_COLOR, VK_BLEND_FACTOR_ONE, VK_BLEND_FACTOR_ZERO, VK_BLEND_FACTOR_ONE);
			case CRUMBLING -> blend(blend, VK_BLEND_FACTOR_DST_COLOR, VK_BLEND_FACTOR_SRC_COLOR, VK_BLEND_FACTOR_ONE, VK_BLEND_FACTOR_ZERO);
			case TRANSLUCENT, ORDER_INDEPENDENT -> blend(blend, VK_BLEND_FACTOR_SRC_ALPHA, VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA,
					VK_BLEND_FACTOR_ONE, VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA);
		}
	}

	private static void blend(VkPipelineColorBlendAttachmentState state, int sourceColor, int destinationColor, int sourceAlpha, int destinationAlpha) {
		state.blendEnable(true).colorBlendOp(VK_BLEND_OP_ADD).alphaBlendOp(VK_BLEND_OP_ADD)
				.srcColorBlendFactor(sourceColor).dstColorBlendFactor(destinationColor)
				.srcAlphaBlendFactor(sourceAlpha).dstAlphaBlendFactor(destinationAlpha);
	}
}
