package dev.engine_room.flywheel.backend.vulkan;

import static org.lwjgl.util.shaderc.Shaderc.*;
import static org.lwjgl.vulkan.VK10.*;

import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkShaderModuleCreateInfo;

final class VulkanShader {
	private VulkanShader() {
	}

	static long compile(VkDevice device, int kind, String name, String source) {
		long compiler = shaderc_compiler_initialize();
		long options = shaderc_compile_options_initialize();
		try {
			if (compiler == 0 || options == 0) {
				throw new IllegalStateException("Could not initialize shaderc");
			}
			shaderc_compile_options_set_target_env(options, shaderc_target_env_vulkan, shaderc_env_version_vulkan_1_2);
			long result = shaderc_compile_into_spv(compiler, source, kind, name, "main", options);
			if (result == 0) {
				throw new IllegalStateException("Could not compile " + name);
			}
			try (var stack = MemoryStack.stackPush()) {
				if (shaderc_result_get_compilation_status(result) != shaderc_compilation_status_success) {
					throw new IllegalStateException(name + ": " + shaderc_result_get_error_message(result));
				}
				var info = VkShaderModuleCreateInfo.calloc(stack).sType$Default().pCode(shaderc_result_get_bytes(result));
				var module = stack.mallocLong(1);
				check(vkCreateShaderModule(device, info, null, module), "create shader module " + name);
				return module.get(0);
			} finally {
				shaderc_result_release(result);
			}
		} finally {
			if (options != 0) {
				shaderc_compile_options_release(options);
			}
			if (compiler != 0) {
				shaderc_compiler_release(compiler);
			}
		}
	}

	static void check(int result, String action) {
		if (result != VK_SUCCESS) {
			throw new IllegalStateException("Could not " + action + " (Vulkan result " + result + ")");
		}
	}
}
