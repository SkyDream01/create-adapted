package com.simibubi.create.content.fluids.potion;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.simibubi.create.Create;
import com.simibubi.create.content.kinetics.mixer.MixingRecipe;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe.Builder;
import com.simibubi.create.foundation.recipe.CreateRecipeClientCache;

import net.minecraft.core.Holder.Reference;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.PotionIngredient;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.BrewingRecipe;
import net.minecraft.world.level.Level;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.DataComponentFluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.common.crafting.CompoundIngredient;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

public class PotionMixingRecipes {

	public static final List<Item> SUPPORTED_CONTAINERS =
		List.of(Items.POTION, Items.SPLASH_POTION, Items.LINGERING_POTION);

	private static final Cache<Collection<RecipeHolder<?>>, MixingRecipes> RECIPES =
		CacheBuilder.newBuilder().weakKeys().build();

	public static List<RecipeHolder<MixingRecipe>> createRecipes(Level level) {
		return getRecipes(level).recipes();
	}

	public static Map<Item, List<MixingRecipe>> sortRecipesByItem(Level level) {
		return getRecipes(level).byItem();
	}

	private static MixingRecipes getRecipes(Level level) {
		Collection<RecipeHolder<?>> brewingSource = level.recipeAccess() instanceof RecipeManager manager
			? manager.getRecipes() : CreateRecipeClientCache.getRecipes();
		return RECIPES.asMap().computeIfAbsent(brewingSource, recipes -> {
			List<RecipeHolder<MixingRecipe>> mixing = createRecipesImpl(level, recipes);
			return new MixingRecipes(mixing, sortRecipesByItem(mixing));
		});
	}

	private static List<RecipeHolder<MixingRecipe>> createRecipesImpl(Level level, Collection<RecipeHolder<?>> recipes) {
		List<Reference<Potion>> potions = level.registryAccess().lookupOrThrow(Registries.POTION).listElements().toList();
		List<RecipeHolder<MixingRecipe>> mixingRecipes = new ArrayList<>();
		for (RecipeHolder<?> holder : recipes) {
			if (!(holder.value() instanceof BrewingRecipe brewing))
				continue;
			ItemStack output = brewing.getOutput().create();
			if (!SUPPORTED_CONTAINERS.contains(output.getItem()))
				continue;
			Ingredient reagent = getReagent(brewing.getReagent(), potions);
			if (reagent == null)
				continue;

			FluidStack toFluid = PotionFluidHandler.getFluidFromPotionItem(output);
			toFluid.setAmount(1000);
			for (Item container : SUPPORTED_CONTAINERS) {
				if (!brewing.getInput().ingredient().test(new ItemStack(container)))
					continue;
				for (Reference<Potion> potion : potions) {
					ItemStack input = PotionContents.createItemStack(container, potion);
					if (!brewing.getInput().test(input))
						continue;
					FluidStack fromFluid = PotionFluidHandler.getFluidFromPotionItem(input);
					fromFluid.setAmount(1000);
					mixingRecipes.add(createRecipe("potion_mixing_" + mixingRecipes.size(), reagent, fromFluid, toFluid.copy()));
				}
			}
		}
		return List.copyOf(mixingRecipes);
	}

	private static Ingredient getReagent(PotionIngredient reagent, List<Reference<Potion>> potions) {
		if (reagent.potions().isEmpty())
			return reagent.ingredient();

		Ingredient[] variants = reagent.ingredient().items()
			.flatMap(item -> potions.stream().map(potion -> PotionContents.createItemStack(item.value(), potion)))
			.filter(reagent)
			.map(stack -> DataComponentIngredient.of(false, stack))
			.toArray(Ingredient[]::new);
		return variants.length == 0 ? null : CompoundIngredient.of(variants);
	}

	private record MixingRecipes(List<RecipeHolder<MixingRecipe>> recipes, Map<Item, List<MixingRecipe>> byItem) {}

	private static RecipeHolder<MixingRecipe> createRecipe(String id, Ingredient ingredient, FluidStack fromFluid,
		FluidStack toFluid) {
		Identifier recipeId = Create.asResource(id);
		MixingRecipe recipe = new Builder<>(MixingRecipe::new, recipeId)
			.require(ingredient)
			.require(new SizedFluidIngredient(DataComponentFluidIngredient.of(false, fromFluid), fromFluid.getAmount()))
			.output(toFluid)
			.requiresHeat(HeatCondition.HEATED)
			.build();

		return new RecipeHolder<>(ResourceKey.create(Registries.RECIPE, recipeId), recipe);
	}

	private static Map<Item, List<MixingRecipe>> sortRecipesByItem(List<RecipeHolder<MixingRecipe>> all) {
		Map<Item, List<MixingRecipe>> byItem = new HashMap<>();
		Set<Item> processedItems = new HashSet<>();
		for (RecipeHolder<MixingRecipe> recipe : all) {
			for (Ingredient ingredient : recipe.value()
				.getIngredients()) {
				ingredient.items()
					.forEach(holder -> {
						Item item = holder.value();
						if (processedItems.add(item))
							byItem.computeIfAbsent(item, $ -> new ArrayList<>())
								.add(recipe.value());
					});
			}
			processedItems.clear();
		}
		return byItem;
	}

}
