package dev.engine_room.flywheel.backend.vulkan;

import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;

import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkPhysicalDeviceProperties;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.frontend.FrontendCommandEncoder;

import dev.engine_room.flywheel.backend.FlwBackend;
import dev.engine_room.flywheel.backend.mixin.VulkanCommandEncoderAccessor;

/** Records on Minecraft's graphics submission while keeping Flywheel graphics state in its own pass. */
public final class VulkanFrame {
	private static volatile boolean levelHookAvailable;
	private static volatile Capabilities capabilities;
	private static Draw pending;

	private VulkanFrame() {
	}

	public static void enableLevelHook() {
		levelHookAvailable = true;
	}

	public static boolean isAvailable() {
		var device = RenderSystem.tryGetDevice();
		if (!levelHookAvailable || device == null || !(device.createCommandEncoder() instanceof FrontendCommandEncoder encoder)
				|| !(encoder.backend() instanceof VulkanCommandEncoderAccessor nativeEncoder)) {
			return false;
		}
		VkDevice nativeDevice = nativeEncoder.flywheel$getDevice().vkDevice();
		var cached = capabilities;
		if (cached == null || cached.device() != nativeDevice) {
			try (var stack = MemoryStack.stackPush()) {
				var properties = VkPhysicalDeviceProperties.calloc(stack);
				VK10.vkGetPhysicalDeviceProperties(nativeDevice.getPhysicalDevice(), properties);
				cached = new Capabilities(nativeDevice, properties.limits().maxPerStageDescriptorStorageBuffers()
						>= VulkanScenePipelines.REQUIRED_STORAGE_BUFFERS_PER_STAGE);
				capabilities = cached;
			}
		}
		return cached.supported();
	}

	public static void enqueue(Draw draw) {
		RenderSystem.assertOnRenderThread();
		if (pending != null) {
			throw new IllegalStateException("A Flywheel Vulkan draw is already queued for this pass");
		}
		pending = draw;
	}

	public static Draw takeNextDraw() {
		var draw = pending;
		pending = null;
		return draw;
	}

	public static RenderPass openLoadPass(Supplier<String> label, RenderTarget target) {
		return RenderSystem.getDevice().createCommandEncoder().createRenderPass(label, target.getColorTextureView(),
				Optional.empty(), target.getDepthTextureView(), OptionalDouble.empty());
	}

	public static void draw(RenderTarget target, Draw draw) {
		var encoder = (FrontendCommandEncoder) RenderSystem.getDevice().createCommandEncoder();
		var vulkan = (VulkanCommandEncoder) encoder.backend();
		var nativeEncoder = (VulkanCommandEncoderAccessor) vulkan;
		try {
			draw.prepare(target, nativeEncoder.flywheel$getDevice(), vulkan);
			try (var pass = openLoadPass(() -> "Flywheel Vulkan", target)) {
				draw.record(nativeEncoder.flywheel$getCommandBuffer());
			}
		} catch (RuntimeException error) {
			draw.failed(error);
		}
	}

	public interface Draw {
		void prepare(RenderTarget target, VulkanDevice device, VulkanCommandEncoder encoder);

		void record(VkCommandBuffer commands);

		default void failed(RuntimeException error) {
			FlwBackend.LOGGER.error("Flywheel Vulkan draw failed", error);
		}
	}

	private record Capabilities(VkDevice device, boolean supported) {
	}
}
