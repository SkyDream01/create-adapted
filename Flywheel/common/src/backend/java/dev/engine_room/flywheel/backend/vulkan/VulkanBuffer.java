package dev.engine_room.flywheel.backend.vulkan;

import static org.lwjgl.util.vma.Vma.*;
import static org.lwjgl.vulkan.VK10.*;

import java.nio.ByteBuffer;

import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.vma.VmaAllocationCreateInfo;
import org.lwjgl.util.vma.VmaAllocationInfo;
import org.lwjgl.vulkan.VkBufferCopy;
import org.lwjgl.vulkan.VkBufferCreateInfo;
import org.lwjgl.vulkan.VkCommandBuffer;

import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;

record VulkanBuffer(long buffer, long allocation) {
	static VulkanBuffer allocate(long allocator, long size, int usage) {
		try (var stack = MemoryStack.stackPush()) {
			var info = VkBufferCreateInfo.calloc(stack)
					.sType$Default().size(size).usage(usage).sharingMode(VK_SHARING_MODE_EXCLUSIVE);
			var memory = VmaAllocationCreateInfo.calloc(stack).usage(VMA_MEMORY_USAGE_AUTO_PREFER_DEVICE);
			var buffer = stack.mallocLong(1);
			var allocation = stack.mallocPointer(1);
			VulkanShader.check(vmaCreateBuffer(allocator, info, memory, buffer, allocation, null), "allocate Flywheel buffer");
			return new VulkanBuffer(buffer.get(0), allocation.get(0));
		}
	}

	/** Records a transfer. The caller declares the dependency from the transfer to the first consumer. */
	void upload(long allocator, VulkanCommandEncoder owner, VkCommandBuffer commands, ByteBuffer data) {
		int size = data.remaining();
		try (var stack = MemoryStack.stackPush()) {
			var info = VkBufferCreateInfo.calloc(stack).sType$Default().size(size)
					.usage(VK_BUFFER_USAGE_TRANSFER_SRC_BIT).sharingMode(VK_SHARING_MODE_EXCLUSIVE);
			var memory = VmaAllocationCreateInfo.calloc(stack).usage(VMA_MEMORY_USAGE_AUTO)
					.flags(VMA_ALLOCATION_CREATE_HOST_ACCESS_SEQUENTIAL_WRITE_BIT | VMA_ALLOCATION_CREATE_MAPPED_BIT);
			var stagingBuffer = stack.mallocLong(1);
			var stagingAllocation = stack.mallocPointer(1);
			var mapped = VmaAllocationInfo.calloc(stack);
			VulkanShader.check(vmaCreateBuffer(allocator, info, memory, stagingBuffer, stagingAllocation, mapped), "allocate Flywheel staging buffer");
			var staging = new VulkanBuffer(stagingBuffer.get(0), stagingAllocation.get(0));
			owner.queueForDestroy(() -> staging.destroy(allocator));
			MemoryUtil.memCopy(MemoryUtil.memAddress(data), mapped.pMappedData(), size);
			vmaFlushAllocation(allocator, staging.allocation(), 0, size);
			var copy = VkBufferCopy.calloc(1, stack).size(size);
			vkCmdCopyBuffer(commands, staging.buffer(), buffer, copy);
		}
	}

	void destroy(long allocator) {
		vmaDestroyBuffer(allocator, buffer, allocation);
	}
}
