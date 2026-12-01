package com.simibubi.create.content.fluids.transfer;

import com.simibubi.create.AllFluids;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.fluids.potion.PotionFluidHandler;
import com.simibubi.create.foundation.fluid.FluidHelper;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public class GenericItemFilling {

	public static boolean canItemBeFilled(Level world, ItemStack stack) {
		if (stack.is(Items.GLASS_BOTTLE) || stack.is(Items.BUCKET))
			return true;
		if (stack.getItem() == Items.MILK_BUCKET)
			return false;

		ResourceHandler<FluidResource> capability = accessForSingleItem(stack.copy())
			.getCapability(Capabilities.Fluid.ITEM);
		if (capability == null)
			return false;
		return true;
	}

	public static int getRequiredAmountForItem(Level world, ItemStack stack, FluidStack availableFluid) {
		if (stack.getItem() == Items.GLASS_BOTTLE && canFillGlassBottleInternally(availableFluid))
			return PotionFluidHandler.getRequiredAmountForFilledBottle(stack, availableFluid);
		if (stack.getItem() == Items.BUCKET) {
			Item filledBucket = availableFluid.getFluid()
				.getBucket();
			if (filledBucket == null || filledBucket == Items.AIR)
				return -1;
			return 1000;
		}

		ResourceHandler<FluidResource> capability = accessForSingleItem(stack.copy())
			.getCapability(Capabilities.Fluid.ITEM);
		if (capability == null)
			return -1;
		try (Transaction transaction = Transaction.openRoot()) {
			int filled = capability.insert(FluidResource.of(availableFluid), availableFluid.getAmount(), transaction);
			return filled == 0 ? -1 : filled;
		}
	}

	private static boolean canFillGlassBottleInternally(FluidStack availableFluid) {
		Fluid fluid = availableFluid.getFluid();
		if (fluid.isSame(Fluids.WATER))
			return true;
		if (fluid.isSame(AllFluids.POTION.get()))
			return true;
		if (fluid.isSame(AllFluids.TEA.get()))
			return true;
		return false;
	}

	public static ItemStack fillItem(Level world, int requiredAmount, ItemStack stack, FluidStack availableFluid) {
		FluidStack toFill = availableFluid.copy();
		toFill.setAmount(requiredAmount);
		availableFluid.shrink(requiredAmount);

		if (stack.getItem() == Items.GLASS_BOTTLE && canFillGlassBottleInternally(toFill)) {
			ItemStack fillBottle;
			Fluid fluid = toFill.getFluid();
			if (FluidHelper.isWater(fluid))
				fillBottle = PotionContents.createItemStack(Items.POTION, Potions.WATER);
			else if (fluid.isSame(AllFluids.TEA.get()))
				fillBottle = AllItems.BUILDERS_TEA.asStack();
			else
				fillBottle = PotionFluidHandler.fillBottle(stack, toFill);
			stack.shrink(1);
			return fillBottle;
		}

		if (stack.getItem() == Items.BUCKET) {
			Item filledBucket = toFill.getFluid()
				.getBucket();
			if (filledBucket == null || filledBucket == Items.AIR)
				return ItemStack.EMPTY;
			stack.shrink(1);
			return new ItemStack(filledBucket);
		}

		ItemStack split = stack.copy();
		split.setCount(1);
		ItemAccess itemAccess = accessForSingleItem(split);
		ResourceHandler<FluidResource> capability = itemAccess.getCapability(Capabilities.Fluid.ITEM);
		if (capability == null)
			return ItemStack.EMPTY;
		try (Transaction transaction = Transaction.openRoot()) {
			int filled = capability.insert(FluidResource.of(toFill), requiredAmount, transaction);
			if (filled != requiredAmount)
				return ItemStack.EMPTY;
			transaction.commit();
			ItemStack container = itemAccess.getResource()
				.toStack(itemAccess.getAmount());
			stack.shrink(1);
			return container;
		}
	}

	private static ItemAccess accessForSingleItem(ItemStack stack) {
		return ItemAccess.forHandlerIndexStrict(VanillaContainerWrapper.of(new SimpleContainer(stack)), 0);
	}

}
