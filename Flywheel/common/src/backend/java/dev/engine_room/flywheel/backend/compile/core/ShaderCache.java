package dev.engine_room.flywheel.backend.compile.core;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import dev.engine_room.flywheel.backend.gl.shader.GlShader;
import dev.engine_room.flywheel.backend.gl.shader.ShaderType;
import dev.engine_room.flywheel.backend.glsl.GlslVersion;
import dev.engine_room.flywheel.backend.glsl.SourceComponent;

public class ShaderCache {
	private final Map<ShaderKey, ShaderResult> inner = new HashMap<>();

	public ShaderCache() {
	}

	public GlShader compile(GlslVersion glslVersion, ShaderType shaderType, String name, Consumer<Compilation> callback, List<SourceComponent> sourceComponents) {
		var key = new ShaderKey(glslVersion, shaderType, name);
		var cached = inner.get(key);
		if (cached != null) {
			return cached.unwrap();
		}

		var assembled = Compilation.assemble(glslVersion, shaderType, callback, sourceComponents);
		ShaderResult out = assembled.compile(shaderType, name);
		inner.put(key, out);
		return out.unwrap();
	}

	public void delete() {
		inner.values()
				.stream()
				.filter(r -> r instanceof ShaderResult.Success)
				.map(ShaderResult::unwrap)
				.forEach(GlShader::delete);
		inner.clear();
	}

	private record ShaderKey(GlslVersion glslVersion, ShaderType shaderType, String name) {
	}
}
