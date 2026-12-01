package com.simibubi.create.infrastructure.gametest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import com.simibubi.create.Create;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.infrastructure.gametest.tests.TestContraptions;
import com.simibubi.create.infrastructure.gametest.tests.TestFluids;
import com.simibubi.create.infrastructure.gametest.tests.TestItems;
import com.simibubi.create.infrastructure.gametest.tests.TestMisc;
import com.simibubi.create.infrastructure.gametest.tests.TestProcessing;
import com.simibubi.create.infrastructure.gametest.tests.TestRegressions;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CreateGameTests {
	private static final int FIXTURE_PADDING = 5;
	private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
		DeferredRegister.create(Registries.TEST_FUNCTION, Create.ID);
	private static final List<CreateTestFunction> TESTS = Stream.of(TestContraptions.class, TestFluids.class,
			TestItems.class, TestMisc.class, TestProcessing.class, TestRegressions.class)
		.flatMap(type -> Arrays.stream(type.getDeclaredMethods()))
		.filter(method -> method.isAnnotationPresent(GameTest.class))
		.map(CreateTestFunction::from)
		.sorted(Comparator.comparing(CreateTestFunction::id))
		.toList();

	private CreateGameTests() {}

	public static void register(IEventBus bus) {
		for (CreateTestFunction test : TESTS)
			FUNCTIONS.register(test.id().getPath(), () -> test::run);
		FUNCTIONS.register(bus);
		bus.addListener(CreateGameTests::registerTests);
	}

	public static void reconnectFixtureKinetics(ServerLevel level, AABB bounds) {
		// Test structures skip placement callbacks, and their saved sources still
		// point into the recording world. Rebuild the network before any block ticks.
		List<KineticBlockEntity> kinetics = new ArrayList<>();
		BlockPos min = BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ);
		BlockPos max = BlockPos.containing(Math.nextDown(bounds.maxX), Math.nextDown(bounds.maxY), Math.nextDown(bounds.maxZ));
		for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
			if (level.getBlockEntity(pos) instanceof KineticBlockEntity kinetic) {
				kinetic.setNetwork(null);
				kinetic.clearKineticInformation();
				kinetic.updateSpeed = true;
				kinetics.add(kinetic);
			}
		}
		for (KineticBlockEntity kinetic : kinetics) {
			if (kinetic instanceof BeltBlockEntity belt && belt.beltLength == 0)
				BeltBlock.initBelt(level, belt.getBlockPos());
		}
		for (KineticBlockEntity kinetic : kinetics) {
			if (kinetic instanceof GeneratingKineticBlockEntity generator)
				generator.updateGeneratedRotation();
		}
	}

	private static void registerTests(RegisterGameTestsEvent event) {
		var environment = event.registerEnvironment(Create.asResource("game_tests"),
			new TestEnvironmentDefinition.AllOf(List.of()));
		for (CreateTestFunction test : TESTS) {
			GameTest options = test.options();
			ResourceKey<Consumer<GameTestHelper>> function = ResourceKey.create(Registries.TEST_FUNCTION, test.id());
			var data = new TestData<>(environment, Level.OVERWORLD, test.structure(), options.timeoutTicks(),
				options.setupTicks(), options.required(), Rotation.values()[Math.floorMod(options.rotationSteps(), 4)],
				false, options.attempts(), options.requiredSuccesses(), true, FIXTURE_PADDING);
			event.registerTest(test.id(), new FunctionGameTestInstance(function, data));
		}
	}
}
