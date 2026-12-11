package dev.engine_room.flywheel.backend.vulkan;

import java.util.List;

import dev.engine_room.flywheel.api.backend.RenderContext;
import dev.engine_room.flywheel.backend.FlwBackend;
import dev.engine_room.flywheel.backend.engine.EngineImpl;
import dev.engine_room.flywheel.backend.engine.uniform.Uniforms;
import net.minecraft.world.level.LevelAccessor;

public final class VulkanEngine extends EngineImpl {
	private final VulkanDrawManager draws;

	public VulkanEngine(LevelAccessor level, boolean indirect) {
		this(level, new VulkanDrawManager(indirect));
	}

	private VulkanEngine(LevelAccessor level, VulkanDrawManager draws) {
		super(level, draws, 256);
		this.draws = draws;
	}

	public static boolean isSupported(boolean indirect) {
		return VulkanFrame.isAvailable() && !VulkanDrawManager.hasFailed(indirect);
	}

	public static void onResourceReload() {
		VulkanDrawManager.clearFailures();
	}

	@Override
	public void render(RenderContext context) {
		try {
			Uniforms.update(context);
			environmentStorage().flush();
			draws.render(lightStorage(), environmentStorage());
		} catch (RuntimeException error) {
			FlwBackend.LOGGER.error("Could not prepare Flywheel Vulkan frame", error);
			draws.triggerFallback();
		}
	}

	@Override
	public void renderCrumbling(RenderContext context, List<CrumblingBlock> blocks) {
		// The active NeoForge render integration handles vanilla crumbling in its own pass.
	}
}
