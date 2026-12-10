package com.simibubi.create.infrastructure.gametest.tests;

import static com.simibubi.create.infrastructure.gametest.CreateGameTestHelper.FIFTEEN_SECONDS;
import static com.simibubi.create.infrastructure.gametest.CreateGameTestHelper.TEN_SECONDS;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.redstone.thresholdSwitch.ThresholdSwitchBlockEntity;
import com.simibubi.create.content.schematics.SchematicExport;
import com.simibubi.create.content.schematics.SchematicItem;
import com.simibubi.create.content.schematics.SchematicPrinter;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity.State;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import com.simibubi.create.foundation.utility.CreatePaths;
import com.simibubi.create.infrastructure.gametest.CreateGameTestHelper;
import com.simibubi.create.infrastructure.gametest.GameTestGroup;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.simibubi.create.infrastructure.gametest.GameTest;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntityTypes;

@GameTestGroup(path = "misc")
public class TestMisc {
	@GameTest(template = "schematicannon")
	public static void legacySchematicPalette(CreateGameTestHelper helper) {
		Path ownerDir = CreatePaths.UPLOADED_SCHEMATICS_DIR.resolve("Deployer");
		try {
			Files.createDirectories(ownerDir);
			Path schematicFile = Files.createTempFile(ownerDir, "legacy_palette_", ".nbt");
			try {
				NbtIo.writeCompressed(TagParser.parseCompoundFully("""
					{DataVersion:3465,size:[1,1,1],blocks:[{pos:[0,0,0],state:0}],
					palette:[{Name:"minecraft:oak_log",Properties:{axis:"x"}}],entities:[]}
					"""), schematicFile);
				ItemStack blueprint = SchematicItem.create(helper.getLevel(), schematicFile.getFileName().toString(), "Deployer");
				BlockPos anchor = helper.absolutePos(new BlockPos(1, 2, 1));
				blueprint.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
				blueprint.set(AllDataComponents.SCHEMATIC_ANCHOR, anchor);
				SchematicPrinter printer = new SchematicPrinter();
				printer.loadSchematic(blueprint, helper.getLevel(), true);
				if (!printer.isLoaded() || printer.isErrored() || !printer.advanceCurrentPos())
					helper.fail("Legacy blueprint did not load");
				printer.handleCurrentTarget((pos, state, blockEntity) -> {
					helper.assertValueEqual(pos, anchor, "legacy block position");
					helper.assertValueEqual(state, Blocks.OAK_LOG.defaultBlockState()
						.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), "legacy block state");
				}, (pos, entity) -> helper.fail("Expected a block in the legacy blueprint"));
			} finally {
				Files.deleteIfExists(schematicFile);
			}
		} catch (IOException | com.mojang.brigadier.exceptions.CommandSyntaxException e) {
			throw new IllegalStateException("Could not create the legacy blueprint", e);
		}
		helper.succeed();
	}

	@GameTest(template = "schematicannon", timeoutTicks = FIFTEEN_SECONDS)
	public static void schematicannon(CreateGameTestHelper helper) {
		// load the structure
		BlockPos whiteEndBottom = helper.absolutePos(new BlockPos(5, 2, 1));
		BlockPos redEndTop = helper.absolutePos(new BlockPos(5, 4, 7));
		ServerLevel level = helper.getLevel();
		SchematicExport.saveSchematic(
			CreatePaths.UPLOADED_SCHEMATICS_DIR.resolve("Deployer"), "schematicannon_gametest", true,
			level, whiteEndBottom, redEndTop
		);
		ItemStack schematic =
			SchematicItem.create(level, "schematicannon_gametest.nbt", "Deployer");
		// deploy to pos
		BlockPos anchor = helper.absolutePos(new BlockPos(1, 2, 1));
		schematic.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
		schematic.set(AllDataComponents.SCHEMATIC_ANCHOR, anchor);
		// setup cannon
		BlockPos cannonPos = new BlockPos(3, 2, 6);
		SchematicannonBlockEntity cannon = helper.getBlockEntity(AllBlockEntityTypes.SCHEMATICANNON.get(), cannonPos);
		cannon.inventory.setStackInSlot(0, schematic);
		// run
		cannon.state = State.RUNNING;
		cannon.statusMsg = "running";
		helper.succeedWhen(() -> {
			if (cannon.state != State.STOPPED) {
				helper.fail("Schematicannon not done");
			}
			BlockPos lastBlock = new BlockPos(1, 4, 7);
			helper.assertBlockPresent(Blocks.WOOL.red(), lastBlock);
		});
	}

	@GameTest(template = "schematicannon", timeoutTicks = TEN_SECONDS)
	public static void schematicannonRestoresListFilter(CreateGameTestHelper helper) {
		BlockPos source = new BlockPos(5, 2, 1);
		BlockPos target = new BlockPos(1, 2, 1);
		BlockPos supply = new BlockPos(3, 2, 5);
		ServerLevel level = helper.getLevel();
		helper.setBlock(source, AllBlocks.SMART_CHUTE.get());
		helper.setBlock(supply, Blocks.CHEST);
		var chest = helper.getBlockEntity(BlockEntityTypes.CHEST, supply);
		var sourceFilter = helper.getBlockEntity(AllBlockEntityTypes.SMART_CHUTE.get(), source)
			.getBehaviour(FilteringBehaviour.TYPE);
		ItemStack listFilter = AllItems.FILTER.asStack();
		listFilter.set(AllDataComponents.FILTER_ITEMS, ItemContainerContents.fromItems(List.of(new ItemStack(Items.IRON_INGOT))));
		listFilter.set(AllDataComponents.FILTER_ITEMS_BLACKLIST, true);
		listFilter.set(AllDataComponents.FILTER_ITEMS_RESPECT_NBT, true);
		ValueSettings settings = new ValueSettings(1, 3);
		sourceFilter.setFilter(listFilter);
		sourceFilter.setValueSettings(null, settings, false);
		chest.setItem(0, AllBlocks.SMART_CHUTE.asStack());
		chest.setItem(1, AllItems.FILTER.asStack());

		BlockPos sourcePos = helper.absolutePos(source);
		var exported = SchematicExport.saveSchematic(CreatePaths.UPLOADED_SCHEMATICS_DIR.resolve("Deployer"),
			"schematicannon_list_filter_gametest", true, level, sourcePos, sourcePos);
		ItemStack schematic = SchematicItem.create(level, exported.fileName(), "Deployer");
		schematic.set(AllDataComponents.SCHEMATIC_DEPLOYED, true);
		schematic.set(AllDataComponents.SCHEMATIC_ANCHOR, helper.absolutePos(target));
		var cannon = helper.getBlockEntity(AllBlockEntityTypes.SCHEMATICANNON.get(), new BlockPos(3, 2, 6));
		cannon.inventory.setStackInSlot(0, schematic);
		cannon.inventory.setStackInSlot(4, new ItemStack(Items.GUNPOWDER));
		cannon.skipMissing = false;
		cannon.state = State.RUNNING;

		helper.startSequence()
			.thenWaitUntil(() -> helper.assertTrue("ready".equals(cannon.statusMsg), "Cannon did not load the blueprint"))
			.thenExecute(() -> cannon.state = State.RUNNING)
			.thenWaitUntil(() -> helper.assertBlockPresent(AllBlocks.SMART_CHUTE.get(), target))
			.thenExecute(() -> {
				helper.assertTrue(chest.getItem(1).isEmpty(), "Cannon did not consume the supplied filter");
				var printedFilter = helper.getBlockEntity(AllBlockEntityTypes.SMART_CHUTE.get(), target)
					.getBehaviour(FilteringBehaviour.TYPE);
				helper.assertTrue(ItemStack.matches(listFilter, printedFilter.getFilter()), "Printed chute lost its list filter");
				helper.assertValueEqual(printedFilter.getValueSettings(), settings, "printed filter amount and mode");
			})
			.thenSucceed();
	}

	@GameTest(template = "shearing")
	public static void shearing(CreateGameTestHelper helper) {
		BlockPos sheepPos = new BlockPos(2, 1, 2);
		Sheep sheep = helper.getFirstEntity(EntityTypes.SHEEP, sheepPos);
		sheep.shear(helper.getLevel(), SoundSource.NEUTRAL, new ItemStack(Items.SHEARS));
		helper.succeedWhen(() -> {
			helper.assertItemEntityPresent(Items.WOOL.white(), sheepPos, 2);
		});
	}

	@GameTest(template = "smart_observer_blocks")
	public static void smartObserverBlocks(CreateGameTestHelper helper) {
		BlockPos lever = new BlockPos(2, 2, 1);
		BlockPos leftLamp = new BlockPos(3, 4, 3);
		BlockPos rightLamp = new BlockPos(1, 4, 3);
		helper.pullLever(lever);
		helper.succeedWhen(() -> {
			helper.assertBlockProperty(leftLamp, RedstoneLampBlock.LIT, true);
			helper.assertBlockProperty(rightLamp, RedstoneLampBlock.LIT, false);
		});
	}

	@GameTest(template = "threshold_switch_pulley")
	public static void thresholdSwitchPulley(CreateGameTestHelper helper) {
		BlockPos lever = new BlockPos(3, 7, 1);
		BlockPos switchPos = new BlockPos(1, 6, 1);
		BlockPos finalPos = new BlockPos(2, 2, 1);
		helper.runAfterDelay(10, () -> helper.pullLever(lever));
		helper.succeedWhen(() -> {
			ThresholdSwitchBlockEntity switchBe = helper.getBlockEntity(AllBlockEntityTypes.THRESHOLD_SWITCH.get(), switchPos);
			int level = switchBe.getStockLevel();
			int expectedLevel = helper.absolutePos(finalPos).getY();
			if (level != expectedLevel)
				helper.fail("Unexpected level: " + level);
		});
	}

	@GameTest(template = "netherite_backtank", timeoutTicks = CreateGameTestHelper.TEN_SECONDS)
	public static void netheriteBacktank(CreateGameTestHelper helper) {
		BlockPos lava = new BlockPos(2, 2, 3);
		BlockPos zombieSpawn = lava.above(2);
		BlockPos armorStandPos = new BlockPos(2, 2, 1);
		helper.runAtTickTime(5, () -> {
			Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, zombieSpawn);
			ArmorStand armorStand = helper.getFirstEntity(EntityTypes.ARMOR_STAND, armorStandPos);
			for (EquipmentSlot slot : EquipmentSlot.values()) {
				zombie.setItemSlot(slot, armorStand.getItemBySlot(slot).copy());
			}
		});
		helper.succeedWhen(() -> {
			helper.assertSecondsPassed(9);
			helper.assertEntityPresent(EntityTypes.ZOMBIE, lava);
		});
	}

	@GameTest(template = "nixie_tube_power", timeoutTicks = TEN_SECONDS)
	public static void nixieTubePower(CreateGameTestHelper helper) {
		BlockPos nixieTube1 = new BlockPos(1, 2, 2);
		BlockPos nixieTube2 = new BlockPos(2, 3, 2);
		BlockPos nixieTube3 = new BlockPos(3, 3, 2);

		BlockPos lever1 = new BlockPos(1, 2, 1);
		BlockPos lever2 = new BlockPos(2, 4, 1);
		BlockPos lever3 = new BlockPos(3, 2, 1);

		helper.startSequence()

			// Make sure signal strength is correct
			.thenExecute(() -> helper.powerLever(lever3))
			.thenExecuteAfter(10, () -> helper.assertNixiePower(nixieTube1, 12))

			// Make sure it displays the best signal strength
			.thenExecute(() -> helper.powerLever(lever1))
			.thenExecuteAfter(10, () -> helper.assertNixiePower(nixieTube1, 15))

			// Make sure other nixie tubes don't get powered by redstone that isn't directly targeting them
			// Regression test for: https://github.com/Creators-of-Create/Create/issues/8734
			.thenExecute(() -> {
				helper.assertNixiePower(nixieTube2, 0);
				helper.assertNixiePower(nixieTube3, 0);
			})

			// Reset the other levers
			.thenExecute(() -> {
				helper.unpowerLever(lever1);
				helper.unpowerLever(lever3);
			})

			// Make sure nixie tubes don't send power between themselves
			.thenExecute(() -> helper.powerLever(lever2))
			.thenExecuteAfter(10, () -> {
				helper.assertNixiePower(nixieTube2, 15);
				helper.assertNixiePower(nixieTube3, 0);
			})

			// :)
			.thenSucceed();
	}
}

