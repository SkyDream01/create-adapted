package dev.engine_room.flywheel.backend.vulkan;

import static org.lwjgl.util.shaderc.Shaderc.*;
import static org.lwjgl.vulkan.KHRPushDescriptor.VK_DESCRIPTOR_SET_LAYOUT_CREATE_PUSH_DESCRIPTOR_BIT_KHR;
import static org.lwjgl.vulkan.VK10.*;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.*;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;

import dev.engine_room.flywheel.api.instance.InstanceType;
import dev.engine_room.flywheel.api.material.Material;
import dev.engine_room.flywheel.api.model.Mesh;
import dev.engine_room.flywheel.backend.InternalVertex;
import dev.engine_room.flywheel.backend.compile.FlwPrograms;
import dev.engine_room.flywheel.backend.compile.component.InstanceStructComponent;
import dev.engine_room.flywheel.backend.compile.component.SsboInstanceComponent;
import dev.engine_room.flywheel.backend.compile.core.Compilation;
import dev.engine_room.flywheel.backend.gl.shader.ShaderType;
import dev.engine_room.flywheel.backend.glsl.GlslVersion;
import dev.engine_room.flywheel.lib.util.ResourceUtil;

final class VulkanScenePipelines {
	static final int REQUIRED_STORAGE_BUFFERS_PER_STAGE = 6;
	private static final int MESH_RETENTION_FRAMES = 120;
	private final Map<GraphicsKey, Long> graphics = new HashMap<>();
	private final Map<InstanceType<?>, Long> culling = new HashMap<>();
	private final Map<Mesh, CachedMesh> meshes = new IdentityHashMap<>();
	private long frame;
	private VulkanDevice device;
	private VulkanCommandEncoder encoder;
	long graphicsLayout;
	long computeLayout;
	private long graphicsDescriptors;
	private long computeDescriptors;
	private long apply;
	private boolean logged;

	void initialize(VulkanDevice device, VulkanCommandEncoder encoder) {
		if (this.device == device) {
			return;
		}
		delete();
		this.device = device;
		this.encoder = encoder;
		try (var stack = MemoryStack.stackPush()) {
			graphicsDescriptors = descriptors(stack, VK_SHADER_STAGE_VERTEX_BIT | VK_SHADER_STAGE_FRAGMENT_BIT, 1, 2, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15);
			computeDescriptors = descriptors(stack, VK_SHADER_STAGE_COMPUTE_BIT, 0, 1, 2, 3, 4, 7, 8, 9, 10, 11, 12);
			graphicsLayout = layout(stack, graphicsDescriptors, true);
			computeLayout = layout(stack, computeDescriptors, false);
		}
	}

	void beginFrame() {
		frame++;
		meshes.values().removeIf(mesh -> {
			if (frame - mesh.lastUsed < MESH_RETENTION_FRAMES) {
				return false;
			}
			retireMesh(mesh.buffers);
			return true;
		});
	}

	MeshBuffers mesh(Mesh mesh, Supplier<MeshBuffers> upload) {
		var cached = meshes.computeIfAbsent(mesh, ignored -> new CachedMesh(upload.get()));
		cached.lastUsed = frame;
		return cached.buffers;
	}

	private void retireMesh(MeshBuffers mesh) {
		var allocator = device.vma();
		encoder.queueForDestroy(() -> {
			mesh.indices.destroy(allocator);
			mesh.vertices.destroy(allocator);
		});
	}

	private long descriptors(MemoryStack stack, int stages, int... indices) {
		var bindings = VkDescriptorSetLayoutBinding.calloc(indices.length, stack);
		for (int i = 0; i < indices.length; i++) {
			int index = indices[i];
			int type = index < 8 ? VK_DESCRIPTOR_TYPE_STORAGE_BUFFER : index < 13 ? VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER : VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER;
			bindings.get(i).binding(index).descriptorType(type).descriptorCount(1).stageFlags(stages);
		}
		var info = VkDescriptorSetLayoutCreateInfo.calloc(stack).sType$Default()
				.flags(VK_DESCRIPTOR_SET_LAYOUT_CREATE_PUSH_DESCRIPTOR_BIT_KHR).pBindings(bindings);
		var handle = stack.mallocLong(1);
		VulkanShader.check(vkCreateDescriptorSetLayout(device.vkDevice(), info, null, handle), "create Flywheel descriptor layout");
		return handle.get(0);
	}

	private long layout(MemoryStack stack, long descriptors, boolean graphics) {
		var info = VkPipelineLayoutCreateInfo.calloc(stack).sType$Default().pSetLayouts(stack.longs(descriptors));
		if (graphics) {
			info.pPushConstantRanges(VkPushConstantRange.calloc(1, stack).size(Integer.BYTES).stageFlags(VK_SHADER_STAGE_VERTEX_BIT));
		}
		var handle = stack.mallocLong(1);
		VulkanShader.check(vkCreatePipelineLayout(device.vkDevice(), info, null, handle), "create Flywheel pipeline layout");
		return handle.get(0);
	}

	long graphics(RenderTarget target, InstanceType<?> type, Material material, boolean embedded) {
		var key = new GraphicsKey(target.getColorTexture().getFormat(), target.getDepthTexture().getFormat(), type, material, embedded);
		return graphics.computeIfAbsent(key, unused -> compileGraphics(target, type, material, embedded));
	}

	private long compileGraphics(RenderTarget target, InstanceType<?> type, Material material, boolean embedded) {
		var vk = device.vkDevice();
		long vertex = VulkanShader.compile(vk, shaderc_glsl_vertex_shader, type.vertexShader().toString(), VulkanFlywheelShaders.vertex(type, material, embedded));
		long fragment = 0;
		try {
			fragment = VulkanShader.compile(vk, shaderc_glsl_fragment_shader, material.shaders().fragmentSource().toString(), VulkanFlywheelShaders.fragment(material, embedded));
			return VulkanGraphicsPipeline.create(target, vk, graphicsLayout, material, vertex, fragment, InternalVertex.ATTRIBUTES.size());
		} finally {
			vkDestroyShaderModule(vk, fragment, null);
			vkDestroyShaderModule(vk, vertex, null);
		}
	}

	long cull(InstanceType<?> type) {
		return culling.computeIfAbsent(type, this::compileCulling);
	}

	private long compileCulling(InstanceType<?> type) {
		var sources = FlwPrograms.SOURCES;
		var program = Compilation.assemble(GlslVersion.V450, ShaderType.COMPUTE, compilation -> compilation.define("_FLW_VULKAN"), List.of(
				sources.get(ResourceUtil.rl("internal/indirect/cull_api_impl.glsl")), new InstanceStructComponent(type),
				sources.get(type.cullShader()), new SsboInstanceComponent(type), sources.get(ResourceUtil.rl("internal/indirect/cull.glsl"))));
		return compileCompute(type.cullShader().toString(), program);
	}

	long apply() {
		if (apply == 0) {
			var source = FlwPrograms.SOURCES.get(ResourceUtil.rl("internal/indirect/apply.glsl"));
			apply = compileCompute("flywheel_apply.comp", Compilation.assemble(GlslVersion.V450, ShaderType.COMPUTE,
					compilation -> compilation.define("_FLW_SUBGROUP_SIZE", "32"), List.of(source)));
		}
		return apply;
	}

	private long compileCompute(String name, Compilation source) {
		var vk = device.vkDevice();
		long shader = VulkanShader.compile(vk, shaderc_glsl_compute_shader, name, source.source());
		try (var stack = MemoryStack.stackPush()) {
			var info = VkComputePipelineCreateInfo.calloc(1, stack).sType$Default().layout(computeLayout);
			info.stage().sType$Default().stage(VK_SHADER_STAGE_COMPUTE_BIT).module(shader).pName(stack.UTF8("main"));
			var handle = stack.mallocLong(1);
			VulkanShader.check(vkCreateComputePipelines(vk, VK_NULL_HANDLE, info, null, handle), "create Flywheel compute pipeline");
			return handle.get(0);
		} finally {
			vkDestroyShaderModule(vk, shader, null);
		}
	}

	void delete() {
		if (device == null) {
			return;
		}
		var vk = device.vkDevice();
		graphics.values().forEach(pipeline -> encoder.queueForDestroy(() -> vkDestroyPipeline(vk, pipeline, null)));
		culling.values().forEach(pipeline -> encoder.queueForDestroy(() -> vkDestroyPipeline(vk, pipeline, null)));
		long applyPipeline = apply;
		long graphicsPipelineLayout = graphicsLayout;
		long computePipelineLayout = computeLayout;
		long graphicsDescriptorLayout = graphicsDescriptors;
		long computeDescriptorLayout = computeDescriptors;
		encoder.queueForDestroy(() -> {
			vkDestroyPipeline(vk, applyPipeline, null);
			vkDestroyPipelineLayout(vk, graphicsPipelineLayout, null);
			vkDestroyPipelineLayout(vk, computePipelineLayout, null);
			vkDestroyDescriptorSetLayout(vk, graphicsDescriptorLayout, null);
			vkDestroyDescriptorSetLayout(vk, computeDescriptorLayout, null);
		});
		graphics.clear();
		culling.clear();
		meshes.values().forEach(mesh -> retireMesh(mesh.buffers));
		meshes.clear();
		apply = graphicsLayout = computeLayout = graphicsDescriptors = computeDescriptors = 0;
		device = null;
		logged = false;
	}

	void reportDraws(boolean indirect, int count) {
		if (count > 0 && !logged) {
			logged = true;
			dev.engine_room.flywheel.backend.FlwBackend.LOGGER.info("Flywheel Vulkan {} recorded {} model draws", indirect ? "indirect" : "instancing", count);
		}
	}

	private record GraphicsKey(GpuFormat color, GpuFormat depth, InstanceType<?> type, Material material, boolean embedded) {
	}

	record MeshBuffers(VulkanBuffer vertices, VulkanBuffer indices, int indexCount) {
	}

	private static final class CachedMesh {
		final MeshBuffers buffers;
		long lastUsed;

		CachedMesh(MeshBuffers buffers) {
			this.buffers = buffers;
		}
	}
}
