package com.simibubi.create.foundation.sound;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.infrastructure.config.AllConfigs;

import net.createmod.catnip.api.data.Pair;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;

public class SoundScapes {

	static final int MAX_AMBIENT_SOURCE_DISTANCE = 16;
	static final int SOUND_VOLUME_ARG_MAX = 15;

	public enum AmbienceGroup {

		KINETIC(SoundScapes::kinetic),
		COG(SoundScapes::cogwheel),
		CRUSHING(SoundScapes::crushing),
		MILLING(SoundScapes::milling),

		;

		private final Function<Float, SoundScape> factory;

		private AmbienceGroup(Function<Float, SoundScape> factory) {
			this.factory = factory;
		}

		public SoundScape instantiate(float pitch) {
			return factory.apply(pitch);
		}

	}

	private static SoundScape kinetic(float pitch) {
		return new SoundScape(pitch).continuous(SoundEvents.MINECART_INSIDE, .25f, 1);
	}

	private static SoundScape cogwheel(float pitch) {
		return new SoundScape(pitch).continuous(AllSoundEvents.COGS.getMainEvent(), 1.5f, 1);
	}

	private static SoundScape crushing(float pitch) {
		return new SoundScape(pitch).repeating(AllSoundEvents.CRUSHING_1.getMainEvent(), 1.545f, .75f, 1)
			.repeating(AllSoundEvents.CRUSHING_2.getMainEvent(), 0.425f, .75f, 2)
			.repeating(AllSoundEvents.CRUSHING_3.getMainEvent(), 2f, 1.75f, 2);
	}

	private static SoundScape milling(float pitch) {
		return new SoundScape(pitch).repeating(AllSoundEvents.CRUSHING_1.getMainEvent(), 1.545f, .75f, 1)
			.repeating(AllSoundEvents.CRUSHING_2.getMainEvent(), 0.425f, .75f, 2);
	}

	enum PitchGroup {
		VERY_LOW, LOW, NORMAL, HIGH, VERY_HIGH
	}

	private static final Map<Pair<AmbienceGroup, PitchGroup>, SoundScape> activeSounds = new HashMap<>();

	public static void play(AmbienceGroup group, BlockPos pos, float pitch) {
		if (!AllConfigs.client().enableAmbientSounds.get())
			return;
		Entity camera = Minecraft.getInstance().getCameraEntity();
		if (camera == null || !pos.closerToCenterThan(camera.position(), MAX_AMBIENT_SOURCE_DISTANCE))
			return;

		Pair<AmbienceGroup, PitchGroup> key = Pair.of(group, getGroupFromPitch(pitch));
		activeSounds.computeIfAbsent(key, $ -> group.instantiate(pitch)).addSource(pos);
	}

	public static void tick() {
		if (!AllConfigs.client().enableAmbientSounds.get()) {
			invalidateAll();
			return;
		}
		activeSounds.values().removeIf(sound -> !sound.tick());
	}

	public static void invalidateAll() {
		activeSounds.values().forEach(SoundScape::remove);
		activeSounds.clear();
	}

	public static PitchGroup getGroupFromPitch(float pitch) {
		if (pitch < .70)
			return PitchGroup.VERY_LOW;
		if (pitch < .90)
			return PitchGroup.LOW;
		if (pitch < 1.10)
			return PitchGroup.NORMAL;
		if (pitch < 1.30)
			return PitchGroup.HIGH;
		return PitchGroup.VERY_HIGH;
	}

}
