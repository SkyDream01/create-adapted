package dev.engine_room.flywheel.backend.vulkan;

import static org.lwjgl.vulkan.KHRPushDescriptor.vkCmdPushDescriptorSetKHR;
import static org.lwjgl.vulkan.VK10.*;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.*;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuSampler;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;

import dev.engine_room.flywheel.api.material.Material;
import dev.engine_room.flywheel.api.model.Mesh;
import dev.engine_room.flywheel.backend.InternalVertex;
import dev.engine_room.flywheel.backend.engine.CpuArena;
import dev.engine_room.flywheel.backend.engine.LightStorage;
import dev.engine_room.flywheel.backend.engine.MaterialEncoder;
import dev.engine_room.flywheel.backend.engine.MaterialRenderState;
import dev.engine_room.flywheel.backend.engine.embed.EnvironmentStorage;
import dev.engine_room.flywheel.backend.engine.indirect.BufferBindings;
import dev.engine_room.flywheel.backend.engine.indirect.IndirectBuffers;
import dev.engine_room.flywheel.backend.engine.uniform.Uniforms;
import dev.engine_room.flywheel.lib.memory.MemoryBlock;
import net.minecraft.client.Minecraft;

final class VulkanSceneFrame implements VulkanFrame.Draw {
	private static final int DRAW_STRIDE = (int) IndirectBuffers.DRAW_COMMAND_STRIDE;
	private static final int MODEL_STRIDE = (int) IndirectBuffers.MODEL_STRIDE;
	private static final int GROUP_SIZE = 32;
	private static final Comparator<Draw> ORDER = Comparator.comparingInt(Draw::bias).thenComparingInt(Draw::meshIndex)
			.thenComparing(Draw::material, MaterialRenderState.COMPARATOR);

	private final VulkanScenePipelines pipelines;
	private final List<VulkanInstancer<?>> instancers;
	private final LightStorage light;
	private final EnvironmentStorage environments;
	private final boolean indirect;
	private final Runnable fallback;
	private final List<Draw> draws = new ArrayList<>();
	private int width;
	private int height;

	VulkanSceneFrame(VulkanScenePipelines pipelines, List<VulkanInstancer<?>> instancers, LightStorage light,
			EnvironmentStorage environments, boolean indirect, Runnable fallback) {
		this.pipelines = pipelines;
		this.instancers = instancers;
		this.light = light;
		this.environments = environments;
		this.indirect = indirect;
		this.fallback = fallback;
	}

	@Override
	public void prepare(RenderTarget target, VulkanDevice device, VulkanCommandEncoder encoder) {
		width = target.width;
		height = target.height;
		pipelines.initialize(device, encoder);
		pipelines.beginFrame();
		try (var stack = MemoryStack.stackPush()) {
			var commands = encoder.allocateAndBeginTransientCommandBuffer();
			var upload = new Upload(device.vma(), encoder, commands);
			var uniforms = new ArrayList<Binding>();
			for (int binding = Uniforms.FRAME_INDEX; binding <= Uniforms.LEVEL_INDEX; binding++) {
				uniforms.add(upload.data(8 + binding, VK_BUFFER_USAGE_UNIFORM_BUFFER_BIT, Uniforms.data(binding)));
			}
			var matrices = upload.arena(BufferBindings.MATRICES, environments.arena, EnvironmentStorage.MATRIX_SIZE_BYTES);
			var sections = upload.arena(BufferBindings.LIGHT_SECTION, light.arena, LightStorage.SECTION_SIZE_BYTES);
			var lutData = light.createLut();
			var lutBlock = MemoryBlock.calloc(Math.max(1, lutData.size()), Integer.BYTES);
			Binding lut;
			try {
				for (int i = 0; i < lutData.size(); i++) {
					MemoryUtil.memPutInt(lutBlock.ptr() + (long) i * Integer.BYTES, lutData.getInt(i));
				}
				lut = upload.data(BufferBindings.LIGHT_LUT, VK_BUFFER_USAGE_STORAGE_BUFFER_BIT, lutBlock.asBuffer());
			} finally {
				lutBlock.free();
			}
			var groups = new ArrayList<Group>();
			for (var instancer : instancers) {
				var group = uploadGroup(target, upload, instancer, uniforms, matrices, sections, lut);
				groups.add(group);
			}
			draws.sort(ORDER);
			if (indirect) {
				barrier(commands, VK_PIPELINE_STAGE_TRANSFER_BIT, VK_ACCESS_TRANSFER_WRITE_BIT,
						VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT, VK_ACCESS_UNIFORM_READ_BIT | VK_ACCESS_SHADER_READ_BIT | VK_ACCESS_SHADER_WRITE_BIT);
				for (var group : groups) {
					try (var groupStack = MemoryStack.stackPush()) {
						vkCmdBindPipeline(commands, VK_PIPELINE_BIND_POINT_COMPUTE, group.cullPipeline());
						push(commands, VK_PIPELINE_BIND_POINT_COMPUTE, pipelines.computeLayout, group.computeBindings(), null, groupStack);
						vkCmdDispatch(commands, group.pages(), 1, 1);
						barrier(commands, VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT, VK_ACCESS_SHADER_WRITE_BIT,
								VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT, VK_ACCESS_SHADER_READ_BIT);
						vkCmdBindPipeline(commands, VK_PIPELINE_BIND_POINT_COMPUTE, pipelines.apply());
						vkCmdDispatch(commands, (group.draws() + GROUP_SIZE - 1) / GROUP_SIZE, 1, 1);
					}
				}
			}
			barrier(commands, VK_PIPELINE_STAGE_TRANSFER_BIT | VK_PIPELINE_STAGE_COMPUTE_SHADER_BIT,
					VK_ACCESS_TRANSFER_WRITE_BIT | VK_ACCESS_SHADER_WRITE_BIT, VK_PIPELINE_STAGE_DRAW_INDIRECT_BIT
							| VK_PIPELINE_STAGE_VERTEX_INPUT_BIT | VK_PIPELINE_STAGE_VERTEX_SHADER_BIT | VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT,
					VK_ACCESS_INDIRECT_COMMAND_READ_BIT | VK_ACCESS_VERTEX_ATTRIBUTE_READ_BIT | VK_ACCESS_INDEX_READ_BIT
							| VK_ACCESS_UNIFORM_READ_BIT | VK_ACCESS_SHADER_READ_BIT);
			VulkanShader.check(vkEndCommandBuffer(commands), "finish Flywheel upload and compute");
			encoder.execute(commands);
		}
	}

	private Group uploadGroup(RenderTarget target, Upload upload, VulkanInstancer<?> instancer, List<Binding> uniforms,
			Binding matrices, Binding sections, Binding lut) {
		int count = instancer.instanceCount();
		var model = instancer.model();
		var meshes = model.meshes();
		int pages = (count + GROUP_SIZE - 1) / GROUP_SIZE;
		var instanceData = MemoryBlock.calloc(count, instancer.stride);
		Binding instances;
		try (var stack = MemoryStack.stackPush()) {
			instancer.writeInstances(instanceData.ptr());
			instances = upload.data(BufferBindings.INSTANCE, VK_BUFFER_USAGE_STORAGE_BUFFER_BIT, instanceData.asBuffer());
			var drawData = stack.calloc(meshes.size() * DRAW_STRIDE).asIntBuffer();
			for (var entry : meshes) {
				drawData.put(entry.mesh().indexCount()).put(indirect ? 0 : count).put(0).put(0).put(0);
				drawData.put(0).put(instancer.environment.matrixIndex()).put(0).put(MaterialEncoder.packProperties(entry.material()));
			}
			drawData.flip();
			var commands = upload.data(BufferBindings.DRAW, VK_BUFFER_USAGE_STORAGE_BUFFER_BIT | VK_BUFFER_USAGE_INDIRECT_BUFFER_BIT,
					MemoryUtil.memByteBuffer(MemoryUtil.memAddress(drawData), meshes.size() * DRAW_STRIDE));
			var indices = upload.buffer(BufferBindings.DRAW_INSTANCE_INDEX, VK_BUFFER_USAGE_STORAGE_BUFFER_BIT, count * Integer.BYTES);
			var graphics = new ArrayList<>(uniforms);
			graphics.addAll(List.of(matrices, sections, lut, instances, commands, indices));
			for (int i = 0; i < meshes.size(); i++) {
				var entry = meshes.get(i);
				if (entry.mesh().indexCount() == 0) {
					continue;
				}
				long pipeline = pipelines.graphics(target, instancer.type, entry.material(), instancer.environment.matrixIndex() != 0);
				var mesh = pipelines.mesh(entry.mesh(), () -> upload.mesh(entry.mesh()));
				draws.add(new Draw(instancer.key.bias(), i, entry.material(), pipeline, mesh, commands, graphics, count));
			}
			if (!indirect) {
				var identity = MemoryBlock.malloc((long) count * Integer.BYTES);
				try {
					for (int i = 0; i < count; i++) {
						MemoryUtil.memPutInt(identity.ptr() + (long) i * Integer.BYTES, i);
					}
					upload.copy(indices, identity.asBuffer());
				} finally {
					identity.free();
				}
				return new Group(0, 0, 0, List.of());
			}
			var descriptorData = MemoryBlock.malloc((long) pages * 2 * Integer.BYTES);
			Binding pageBinding;
			try {
				var pageWords = descriptorData.asBuffer().asIntBuffer();
				for (int i = 0; i < pages; i++) {
					int pageCount = Math.min(count - i * GROUP_SIZE, GROUP_SIZE);
					pageWords.put(0).put(-1 >>> (GROUP_SIZE - pageCount));
				}
				pageBinding = upload.data(BufferBindings.PAGE_FRAME_DESCRIPTOR, VK_BUFFER_USAGE_STORAGE_BUFFER_BIT, descriptorData.asBuffer());
			} finally {
				descriptorData.free();
			}
			var sphere = model.boundingSphere();
			var modelData = stack.calloc(MODEL_STRIDE);
			modelData.asIntBuffer().put(0).put(0).put(instancer.environment.matrixIndex())
					.put(Float.floatToIntBits(sphere.x())).put(Float.floatToIntBits(sphere.y()))
					.put(Float.floatToIntBits(sphere.z())).put(Float.floatToIntBits(sphere.w()));
			var modelBinding = upload.data(BufferBindings.MODEL, VK_BUFFER_USAGE_STORAGE_BUFFER_BIT, modelData);
			var compute = new ArrayList<>(uniforms);
			compute.addAll(List.of(indices, matrices, instances, commands, pageBinding, modelBinding));
			return new Group(pipelines.cull(instancer.type), pages, meshes.size(), compute);
		} finally {
			instanceData.free();
		}
	}

	@Override
	public void record(VkCommandBuffer commands) {
		try (var stack = MemoryStack.stackPush()) {
			vkCmdSetViewport(commands, 0, VkViewport.calloc(1, stack).width(width).height(height).minDepth(0).maxDepth(1));
			var scissor = VkRect2D.calloc(1, stack);
			scissor.extent().set(width, height);
			vkCmdSetScissor(commands, 0, scissor);
			for (var draw : draws) {
				try (var drawStack = MemoryStack.stackPush()) {
					vkCmdBindPipeline(commands, VK_PIPELINE_BIND_POINT_GRAPHICS, draw.pipeline());
					push(commands, VK_PIPELINE_BIND_POINT_GRAPHICS, pipelines.graphicsLayout, draw.bindings(), draw.material(), drawStack);
					vkCmdPushConstants(commands, pipelines.graphicsLayout, VK_SHADER_STAGE_VERTEX_BIT, 0, drawStack.ints(draw.meshIndex()));
					vkCmdBindVertexBuffers(commands, 0, drawStack.longs(draw.mesh().vertices().buffer()), drawStack.longs(0));
					vkCmdBindIndexBuffer(commands, draw.mesh().indices().buffer(), 0, VK_INDEX_TYPE_UINT32);
					if (indirect) {
						vkCmdDrawIndexedIndirect(commands, draw.commands().buffer().buffer(), (long) draw.meshIndex() * DRAW_STRIDE, 1, DRAW_STRIDE);
					} else {
						vkCmdDrawIndexed(commands, draw.mesh().indexCount(), draw.instances(), 0, 0, 0);
					}
				}
			}
			pipelines.reportDraws(indirect, draws.size());
		}
	}

	@Override
	public void failed(RuntimeException error) {
		VulkanFrame.Draw.super.failed(error);
		fallback.run();
	}

	private static void barrier(VkCommandBuffer commands, int before, int write, int after, int read) {
		try (var stack = MemoryStack.stackPush()) {
			var memory = VkMemoryBarrier.calloc(1, stack).sType$Default().srcAccessMask(write).dstAccessMask(read);
			vkCmdPipelineBarrier(commands, before, after, 0, memory, null, null);
		}
	}

	private static void push(VkCommandBuffer commands, int bindPoint, long layout, List<Binding> bindings, Material material, MemoryStack stack) {
		int count = bindings.size();
		var writes = VkWriteDescriptorSet.calloc(count + (material == null ? 0 : 3), stack);
		for (int i = 0; i < count; i++) {
			var binding = bindings.get(i);
			var info = VkDescriptorBufferInfo.calloc(1, stack).buffer(binding.buffer().buffer()).range(binding.size());
			int type = binding.index() < 8 ? VK_DESCRIPTOR_TYPE_STORAGE_BUFFER : VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER;
			writes.get(i).sType$Default().dstBinding(binding.index()).descriptorType(type).descriptorCount(1).pBufferInfo(info);
		}
		if (material != null) {
			var minecraft = Minecraft.getInstance();
			var texture = minecraft.getTextureManager().getTexture(material.texture());
			var filter = material.blur() ? FilterMode.LINEAR : FilterMode.NEAREST;
			var diffuse = RenderSystem.getSamplerCache().getSampler(AddressMode.REPEAT, AddressMode.REPEAT, filter, filter, material.mipmap());
			var overlaySampler = RenderSystem.getSamplerCache().getSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.NEAREST, FilterMode.NEAREST, false);
			var lightSampler = RenderSystem.getSamplerCache().getSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false);
			texture(writes.get(count), 13, texture.getTextureView(), diffuse, stack);
			texture(writes.get(count + 1), 14, minecraft.gameRenderer.overlayTexture().getTextureView(), overlaySampler, stack);
			texture(writes.get(count + 2), 15, minecraft.gameRenderer.levelLightmap(), lightSampler, stack);
		}
		vkCmdPushDescriptorSetKHR(commands, bindPoint, layout, 0, writes);
	}

	private static void texture(VkWriteDescriptorSet write, int binding, GpuTextureView view, GpuSampler sampler, MemoryStack stack) {
		var info = VkDescriptorImageInfo.calloc(1, stack).imageLayout(VK_IMAGE_LAYOUT_GENERAL)
				.imageView(((VulkanGpuTextureView) view).vkImageView()).sampler(((VulkanGpuSampler) sampler).vkSampler());
		write.sType$Default().dstBinding(binding).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1).pImageInfo(info);
	}

	private record Group(long cullPipeline, int pages, int draws, List<Binding> computeBindings) {
	}

	private record Draw(int bias, int meshIndex, Material material, long pipeline, VulkanScenePipelines.MeshBuffers mesh, Binding commands,
			List<Binding> bindings, int instances) {
	}

	private record Binding(int index, VulkanBuffer buffer, int size) {
	}

	private record Upload(long allocator, VulkanCommandEncoder encoder, VkCommandBuffer commands) {
		Binding buffer(int binding, int usage, int size) {
			var allocation = VulkanBuffer.allocate(allocator, size, usage | VK_BUFFER_USAGE_TRANSFER_DST_BIT);
			encoder.queueForDestroy(() -> allocation.destroy(allocator));
			return new Binding(binding, allocation, size);
		}

		Binding data(int binding, int usage, ByteBuffer data) {
			var result = buffer(binding, usage, data.remaining());
			copy(result, data);
			return result;
		}

		void copy(Binding destination, ByteBuffer data) {
			destination.buffer().upload(allocator, encoder, commands, data);
		}

		Binding arena(int binding, CpuArena arena, int stride) {
			int size = Math.max(1, arena.capacity()) * stride;
			return data(binding, VK_BUFFER_USAGE_STORAGE_BUFFER_BIT, MemoryUtil.memByteBuffer(arena.indexToPointer(0), size));
		}

		VulkanScenePipelines.MeshBuffers mesh(Mesh mesh) {
			var vertices = MemoryBlock.calloc(mesh.vertexCount(), InternalVertex.STRIDE);
			var indices = MemoryBlock.malloc((long) mesh.indexCount() * Integer.BYTES);
			try {
				var view = InternalVertex.createVertexView();
				view.load(vertices);
				mesh.write(view);
				mesh.indexSequence().fill(indices.ptr(), mesh.indexCount());
				var vertexBuffer = VulkanBuffer.allocate(allocator, vertices.size(), VK_BUFFER_USAGE_VERTEX_BUFFER_BIT | VK_BUFFER_USAGE_TRANSFER_DST_BIT);
				VulkanBuffer indexBuffer = null;
				try {
					indexBuffer = VulkanBuffer.allocate(allocator, indices.size(), VK_BUFFER_USAGE_INDEX_BUFFER_BIT | VK_BUFFER_USAGE_TRANSFER_DST_BIT);
					vertexBuffer.upload(allocator, encoder, commands, vertices.asBuffer());
					indexBuffer.upload(allocator, encoder, commands, indices.asBuffer());
					return new VulkanScenePipelines.MeshBuffers(vertexBuffer, indexBuffer, mesh.indexCount());
				} catch (RuntimeException error) {
					vertexBuffer.destroy(allocator);
					if (indexBuffer != null) {
						indexBuffer.destroy(allocator);
					}
					throw error;
				}
			} finally {
				indices.free();
				vertices.free();
			}
		}
	}
}
