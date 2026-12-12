package dev.engine_room.flywheel.backend.vulkan;

import java.util.List;

import dev.engine_room.flywheel.api.instance.InstanceType;
import dev.engine_room.flywheel.api.material.Material;
import dev.engine_room.flywheel.backend.BackendConfig;
import dev.engine_room.flywheel.backend.InternalVertex;
import dev.engine_room.flywheel.backend.compile.FlwPrograms;
import dev.engine_room.flywheel.backend.compile.component.InstanceStructComponent;
import dev.engine_room.flywheel.backend.compile.component.SsboInstanceComponent;
import dev.engine_room.flywheel.backend.compile.core.Compilation;
import dev.engine_room.flywheel.backend.gl.shader.ShaderType;
import dev.engine_room.flywheel.backend.glsl.GlslVersion;
import dev.engine_room.flywheel.lib.material.CutoutShaders;
import dev.engine_room.flywheel.lib.util.ResourceUtil;

final class VulkanFlywheelShaders {
	private VulkanFlywheelShaders() {
	}

	static String vertex(InstanceType<?> instanceType, Material material, boolean embedded) {
		var sources = FlwPrograms.SOURCES;
		return Compilation.assemble(GlslVersion.V460, ShaderType.VERTEX, compilation -> {
			defineContext(compilation, embedded);
		}, List.of(sources.get(ResourceUtil.rl("internal/api_impl.vert")), new InstanceStructComponent(instanceType),
				sources.get(instanceType.vertexShader()), sources.get(material.shaders().vertexSource()),
				sources.get(InternalVertex.LAYOUT_SHADER), new SsboInstanceComponent(instanceType),
				sources.get(ResourceUtil.rl("internal/indirect/main.vert")))).source();
	}

	private static void defineContext(Compilation compilation, boolean embedded) {
		compilation.define("_FLW_VULKAN");
		// Embedded transforms and world-light sampling must agree across both stages.
		if (embedded) {
			compilation.define("FLW_EMBEDDED");
		}
	}

	static String fragment(Material material, boolean embedded) {
		var sources = FlwPrograms.SOURCES;
		return Compilation.assemble(GlslVersion.V460, ShaderType.FRAGMENT, compilation -> {
			defineContext(compilation, embedded);
			BackendConfig.INSTANCE.lightSmoothness().onCompile(compilation);
			if (material.cutout() != CutoutShaders.OFF) {
				compilation.define("_FLW_USE_DISCARD");
			}
		}, List.of(sources.get(ResourceUtil.rl("internal/api_impl.frag")), sources.get(material.shaders().fragmentSource()),
				sources.get(ResourceUtil.rl("internal/components_header.frag")), sources.get(material.fog().source()),
				sources.get(material.light().source()), sources.get(material.cutout().source()),
				sources.get(ResourceUtil.rl("internal/indirect/main.frag")))).source();
	}
}
