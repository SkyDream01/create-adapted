package dev.engine_room.flywheel.backend.vulkan;

import dev.engine_room.flywheel.api.instance.Instance;
import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.backend.engine.BaseInstancer;
import dev.engine_room.flywheel.backend.engine.InstancerKey;
import dev.engine_room.flywheel.lib.math.MoreMath;

final class VulkanInstancer<I extends Instance> extends BaseInstancer<I> {
	final InstancerKey<I> key;
	final int stride;
	boolean initialized;

	VulkanInstancer(InstancerKey<I> key, Recreate<I> recreate) {
		super(key, recreate);
		this.key = key;
		stride = MoreMath.align4(type.layout().byteSize());
	}

	Model model() {
		return key.model();
	}

	void writeInstances(long pointer) {
		var writer = type.writer();
		for (I instance : instances) {
			writer.write(pointer, instance);
			pointer += stride;
		}
	}

	@Override
	public void delete() {
		clear();
	}
}
