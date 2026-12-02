package com.simibubi.create.infrastructure.gametest.tests;

import static com.simibubi.create.infrastructure.gametest.CreateGameTestHelper.TEN_SECONDS;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.funnel.AbstractFunnelBlock;
import com.simibubi.create.content.logistics.funnel.BeltFunnelBlock;
import com.simibubi.create.content.logistics.funnel.FunnelBlock;
import com.simibubi.create.content.trains.schedule.destination.FetchPackagesInstruction;
import com.simibubi.create.infrastructure.gametest.CreateGameTestHelper;
import com.simibubi.create.infrastructure.gametest.GameTestGroup;

import it.unimi.dsi.fastutil.objects.Object2LongMap;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import com.simibubi.create.infrastructure.gametest.GameTest;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityTypes;

@GameTestGroup(path = "regressions")
public class TestRegressions {
	@GameTest(template = "issue9334_belt_funnel_interactions")
	public static void brassFunnelsRecoverMissedSignalChanges(CreateGameTestHelper helper) {
		BlockPos funnel = new BlockPos(7, 4, 6);
		BlockPos beltFunnel = new BlockPos(9, 4, 6);
		BlockPos source = new BlockPos(8, 4, 6);
		BlockPos inventory = funnel.below();
		helper.setBlock(inventory, Blocks.BARREL);
		helper.setBlock(beltFunnel.below(), AllBlocks.DEPOT.get());
		helper.setBlock(funnel, AllBlocks.BRASS_FUNNEL.getDefaultState()
			.setValue(FunnelBlock.FACING, Direction.UP)
			.setValue(FunnelBlock.EXTRACTING, true));
		helper.setBlock(beltFunnel, AllBlocks.BRASS_BELT_FUNNEL.getDefaultState()
			.setValue(BeltFunnelBlock.SHAPE, BeltFunnelBlock.Shape.PULLING));

		helper.startSequence()
			.thenExecute(() -> helper.setBlock(source, Blocks.REDSTONE_BLOCK))
			.thenExecuteAfter(4, () -> {
				helper.assertBlockProperty(funnel, AbstractFunnelBlock.POWERED, true);
				helper.assertBlockPresent(AllBlocks.BRASS_BELT_FUNNEL.get(), beltFunnel);
				helper.assertBlockProperty(beltFunnel, AbstractFunnelBlock.POWERED, true);
				helper.setBlock(source, Blocks.AIR);
			})
			.thenExecuteAfter(4, () -> {
				helper.assertBlockProperty(funnel, AbstractFunnelBlock.POWERED, false);
				helper.assertBlockProperty(beltFunnel, AbstractFunnelBlock.POWERED, false);
				helper.getLevel().setBlock(helper.absolutePos(source), Blocks.REDSTONE_BLOCK.defaultBlockState(),
					Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			})
			.thenExecuteAfter(15, () -> {
				helper.assertBlockProperty(funnel, AbstractFunnelBlock.POWERED, true);
				helper.assertBlockProperty(beltFunnel, AbstractFunnelBlock.POWERED, true);
				helper.getBlockEntity(BlockEntityTypes.BARREL, inventory).setItem(0, new ItemStack(Items.EMERALD));
			})
			.thenExecuteAfter(4, () -> {
				helper.assertContainerContains(inventory, Items.EMERALD);
				helper.getLevel().setBlock(helper.absolutePos(source), Blocks.AIR.defaultBlockState(),
					Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			})
			.thenExecuteAfter(15, () -> {
				helper.assertBlockProperty(funnel, AbstractFunnelBlock.POWERED, false);
				helper.assertBlockProperty(beltFunnel, AbstractFunnelBlock.POWERED, false);
				helper.assertContainerEmpty(inventory);
				helper.assertItemEntityPresent(Items.EMERALD, funnel, 2);
			})
			.thenSucceed();
	}

	@GameTest(template = "issue9334_belt_funnel_interactions")
	public static void packageRetrievalIgnoresMalformedFilters(CreateGameTestHelper helper) {
		var instruction = new FetchPackagesInstruction();
		helper.assertTrue(instruction.getFilterForRegex().test("Depot A"), "Blank filter should match any address");

		instruction.getData().putString("Text", "Depot *");
		var depotFilter = instruction.getFilterForRegex();
		helper.assertTrue(depotFilter.test("Depot A") && !depotFilter.test("Station A"), "Glob should filter addresses");

		for (String invalid : new String[] {"[", "[[]"}) {
			instruction.getData().putString("Text", invalid);
			var filter = instruction.getFilterForRegex();
			helper.assertTrue(!filter.test("Depot A") && !filter.test(""), "Invalid filter matched an address");
		}
		helper.succeed();
	}

	// https://github.com/Creators-of-Create/Create/issues/9615
	@GameTest(template = "issue9615_efficient_deployers", timeoutTicks = TEN_SECONDS)
	public static void issue9615_efficientDeployers(CreateGameTestHelper helper) {
		final BlockPos lever = new BlockPos(2, 5, 0);
		final BlockPos goal = new BlockPos(1, 3, 4);
		helper.unpowerLever(lever);
		helper.succeedWhen(() -> helper.assertBlockPresent(Blocks.STAINED_GLASS.lime(), goal));
	}

	// Tests to make sure items don't go under funnels when an inventory is full
	// https://github.com/Creators-of-Create/Create/issues/9334
	@GameTest(template = "issue9334_belt_funnel_interactions", timeoutTicks = TEN_SECONDS)
	public static void issue9334_beltFunnelInteractions(CreateGameTestHelper helper) {
		BlockPos lever = new BlockPos(6, 3, 1);

		BlockPos[] startBarrels = CreateGameTestHelper.rowAlongAxis(Axis.X, new BlockPos(1, 3, 1), 6, 2);
		BlockPos[] startBelts = CreateGameTestHelper.rowAlongAxis(Axis.X, new BlockPos(1, 2, 2), 6, 2);
		BlockPos[] endStorages = CreateGameTestHelper.rowAlongAxis(Axis.X, new BlockPos(3, 3, 5), 4, 2);

		helper.unpowerLever(lever);
		helper.succeedWhen(() -> {
			helper.assertItemEntityNotPresent(Items.DIAMOND);

			for (BlockPos storage : endStorages) {
				helper.assertContainerContains(storage, Items.DIAMOND);
			}

			for (BlockPos barrel : startBarrels) {
				Object2LongMap<Item> items = helper.getItemContent(barrel);
				helper.assertValueEqual(
					(int) items.getOrDefault(Items.DIAMOND, -1),
					64 * 5,
					"amount of items left in initial storage"
				);
			}

			for (BlockPos belt : startBelts) {
				helper.assertContainerContains(belt, Items.DIAMOND);
			}
		});
	}
}
