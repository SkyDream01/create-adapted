package net.createmod.catnip.api.client.render;

import java.util.function.Consumer;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline.Builder;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;

import net.createmod.catnip.api.Catnip;
import net.createmod.catnip.api.client.platform.ModClientHooksHelper;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/// Additional [RenderPipeline]s and [Snippets][RenderPipeline.Snippet]s  provided by Catnip.
public class CatnipRenderPipelines {
	/// Normally in GUI rendering the [VertexFormat.Mode] of a pipeline is ignored, and assumed to be quads.
	/// This snippet will indicate that a pipeline should use its actual draw mode.
	public static final RenderPipeline.Snippet USE_DRAW_MODE_IN_GUI_SNIPPET = ModClientHooksHelper.INSTANCE.useDrawModeInGui(RenderPipeline.builder()).buildSnippet();

	public static final RenderPipeline GUI_TRIANGLES = register(
		"gui_triangles",
		builder -> builder.withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
			.withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
			.withCull(false), // TODO: this is set to false specifically for breadcrumb arrows, should this be its own pipeline?
		RenderPipelines.GUI_SNIPPET, USE_DRAW_MODE_IN_GUI_SNIPPET
	),

	POSITION_COLOR_STRIP = register(
		"position_color_strip",
		builder -> builder.withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
			.withPrimitiveTopology(PrimitiveTopology.TRIANGLE_STRIP),
		RenderPipelines.DEBUG_FILLED_SNIPPET
	),

	TRIANGLE_FAN = register(
		"triangle_fan",
		builder -> builder.withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
			.withPrimitiveTopology(PrimitiveTopology.TRIANGLE_FAN),
		RenderPipelines.DEBUG_FILLED_SNIPPET
	),

	// Same block shader and vertex format as a moving translucent block, but
	// without depth writes. Placement ghosts are submitted before translucent
	// chunk blocks, so water can subsequently blend over them just as it did in
	// the pre-26.2 immediate renderer.
	GHOST_BLOCK = registerWithoutDepthWrite("ghost_block", RenderPipelines.TRANSLUCENT_BLOCK);

	public static void init() {}

	private static RenderPipeline register(String name, Consumer<RenderPipeline.Builder> consumer, RenderPipeline.Snippet... snippets) {
		Identifier id = Catnip.id("pipeline/" + name);

		Builder builder = RenderPipeline.builder(snippets);
		consumer.accept(builder);
		RenderPipeline pipeline = builder.withLocation(id).build();

		RenderPipelineRegistry.INSTANCE.register(pipeline);
		return pipeline;
	}

	private static RenderPipeline registerWithoutDepthWrite(String name, RenderPipeline base) {
		DepthStencilState depth = base.getDepthStencilState();
		RenderPipeline pipeline = copyOf(base)
			.withLocation(Catnip.id("pipeline/" + name))
			.withDepthStencilState(new DepthStencilState(depth.depthTest(), false,
				depth.depthBiasScaleFactor(), depth.depthBiasConstant()))
			.build();
		RenderPipelineRegistry.INSTANCE.register(pipeline);
		return pipeline;
	}

	public static Builder copyOf(RenderPipeline base) {
		Builder builder = RenderPipeline.builder()
			.withVertexShader(base.getShaders().get(ShaderType.VERTEX))
			.withFragmentShader(base.getShaders().get(ShaderType.FRAGMENT))
			.withPolygonMode(base.getPolygonMode())
			.withCull(base.isCull())
			.withPrimitiveTopology(base.getPrimitiveTopology())
			.withDepthStencilState(java.util.Optional.ofNullable(base.getDepthStencilState()))
			.withPushConstantSize(base.pushConstantSize());

		base.getShaderDefines().flags().forEach(builder::withShaderDefine);
		base.getShaderDefines().values().forEach((key, value) -> {
			try {
				builder.withShaderDefine(key, Integer.parseInt(value));
			} catch (NumberFormatException ignored) {
				builder.withShaderDefine(key, Float.parseFloat(value));
			}
		});
		base.getBindGroupLayouts().forEach(builder::withBindGroupLayout);

		var colorTargets = base.getColorTargetStates();
		for (int i = 0; i < colorTargets.size(); i++) {
			if (colorTargets.get(i) == null)
				builder.withUnusedColorTargetState(i);
			else
				builder.withColorTargetState(i, colorTargets.get(i));
		}

		var vertexFormats = base.getVertexFormatBindings();
		for (int i = 0; i < vertexFormats.size(); i++)
			if (vertexFormats.get(i) != null)
				builder.withVertexBinding(i, vertexFormats.get(i));
		return builder;
	}
}
