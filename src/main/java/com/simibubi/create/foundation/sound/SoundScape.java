package com.simibubi.create.foundation.sound;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.simibubi.create.infrastructure.config.AllConfigs;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

class SoundScape {
	private final List<ContinuousSound> continuous = new ArrayList<>();
	private final List<RepeatingSound> repeating = new ArrayList<>();
	// Block entities report sources before the client finishes the tick.
	private final Set<BlockPos> sources = new HashSet<>();
	private final float pitch;
	private Vec3 meanPos = Vec3.ZERO;
	private int soundCount;

	public SoundScape(float pitch) {
		this.pitch = pitch;
	}

	public SoundScape continuous(SoundEvent sound, float relativeVolume, float relativePitch) {
		continuous.add(new ContinuousSound(sound, this, pitch * relativePitch, relativeVolume));
		return this;
	}

	public SoundScape repeating(SoundEvent sound, float relativeVolume, float relativePitch, int delay) {
		repeating.add(new RepeatingSound(sound, this, pitch * relativePitch, relativeVolume, delay));
		return this;
	}

	public void addSource(BlockPos pos) {
		sources.add(pos);
	}

	public boolean tick() {
		if (sources.isEmpty()) {
			remove();
			return false;
		}

		boolean starting = soundCount == 0;
		soundCount = sources.size();
		double x = 0;
		double y = 0;
		double z = 0;
		for (BlockPos pos : sources) {
			x += pos.getX();
			y += pos.getY();
			z += pos.getZ();
		}
		meanPos = new Vec3(x / soundCount + .5, y / soundCount + .5, z / soundCount + .5);
		sources.clear();

		if (starting)
			continuous.forEach(Minecraft.getInstance().getSoundManager()::play);
		repeating.forEach(RepeatingSound::tick);
		return true;
	}

	public void remove() {
		soundCount = 0;
		continuous.forEach(ContinuousSound::remove);
	}

	public Vec3 getMeanPos() {
		return meanPos;
	}

	public float getVolume() {
		Entity camera = Minecraft.getInstance().getCameraEntity();
		if (soundCount == 0 || camera == null)
			return 0;
		double distance = camera.position().distanceTo(meanPos);
		float distanceMultiplier = (float) Mth.clampedLerp(distance / SoundScapes.MAX_AMBIENT_SOURCE_DISTANCE, 2, 0);
		float max = AllConfigs.client().ambientVolumeCap.getF();
		float argMax = (float) SoundScapes.SOUND_VOLUME_ARG_MAX;
		return Mth.clamp(soundCount / (argMax * 10f), 0.025f, max) * distanceMultiplier;
	}

}
