package dev.engine_room.flywheel.backend.vulkan;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import dev.engine_room.flywheel.api.backend.Engine;
import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.backend.engine.AbstractInstancer;
import dev.engine_room.flywheel.backend.engine.DrawManager;
import dev.engine_room.flywheel.backend.engine.InstancerKey;
import dev.engine_room.flywheel.backend.engine.LightStorage;
import dev.engine_room.flywheel.backend.engine.MeshPool;
import dev.engine_room.flywheel.backend.engine.embed.EnvironmentStorage;
import net.minecraft.client.Minecraft;

final class VulkanDrawManager extends DrawManager<VulkanInstancer<?>> {
	private static volatile boolean instancingFailed;
	private static volatile boolean indirectFailed;
	private final boolean indirect;
	private final VulkanScenePipelines pipelines = new VulkanScenePipelines();

	VulkanDrawManager(boolean indirect) {
		this.indirect = indirect;
	}

	static boolean hasFailed(boolean indirect) {
		return indirect ? indirectFailed : instancingFailed;
	}

	static void clearFailures() {
		instancingFailed = false;
		indirectFailed = false;
	}

	@Override
	protected <I extends Instance> VulkanInstancer<?> create(InstancerKey<I> key) {
		return new VulkanInstancer<>(key, new AbstractInstancer.Recreate<>(key, this));
	}

	@Override
	protected <I extends Instance> void initialize(InstancerKey<I> key, VulkanInstancer<?> instancer) {
		instancer.initialized = true;
	}

	@Override
	public void render(LightStorage light, EnvironmentStorage environments) {
		super.render(light, environments);
		instancers.values().removeIf(instancer -> instancer.initialized && instancer.instanceCount() == 0);
		var visible = instancers.values().stream().filter(instancer -> instancer.initialized).toList();
		if (!visible.isEmpty()) {
			VulkanFrame.enqueue(new VulkanSceneFrame(pipelines, visible, light, environments, indirect, this::triggerFallback));
		}
	}

	@Override
	public void renderCrumbling(List<Engine.CrumblingBlock> blocks) {
	}

	@Override
	public void triggerFallback() {
		if (hasFailed(indirect)) {
			return;
		}
		if (indirect) {
			indirectFailed = true;
		} else {
			instancingFailed = true;
		}
		Minecraft.getInstance().schedule(() -> Minecraft.getInstance().levelRenderer.resetLevelRenderData());
	}

	@Override
	public @Nullable MeshPool meshPool() {
		return null;
	}

	@Override
	public void delete() {
		instancers.values().forEach(AbstractInstancer::delete);
		super.delete();
		pipelines.delete();
	}
}
