package com.simibubi.create.foundation.data.recipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.simibubi.create.api.data.recipe.BaseRecipeProvider;

import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.neoforge.common.conditions.ConditionalOps;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.conditions.WithConditions;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeOutput;
import net.neoforged.neoforge.data.event.GatherDataEvent;

/** Writes Create's processing and vanilla recipe generators into the datapack. */
public final class RecipeData26 {
	private RecipeData26() {}

	public static void gatherData(GatherDataEvent.Server event) {
		DataGenerator generator = event.getGenerator();
		PackOutput output = generator.getPackOutput();
		CompletableFuture<HolderLookup.Provider> registries = event.getWorldLookupProvider();
		add(generator, output, registries, "compacting", CreateCompactingRecipeGen::new);
		add(generator, output, registries, "crushing", CreateCrushingRecipeGen::new);
		add(generator, output, registries, "cutting", CreateCuttingRecipeGen::new);
		add(generator, output, registries, "deploying", CreateDeployingRecipeGen::new);
		add(generator, output, registries, "emptying", CreateEmptyingRecipeGen::new);
		add(generator, output, registries, "filling", CreateFillingRecipeGen::new);
		add(generator, output, registries, "haunting", CreateHauntingRecipeGen::new);
		add(generator, output, registries, "item application", CreateItemApplicationRecipeGen::new);
		add(generator, output, registries, "milling", CreateMillingRecipeGen::new);
		add(generator, output, registries, "mixing", CreateMixingRecipeGen::new);
		add(generator, output, registries, "mechanical crafting", CreateMechanicalCraftingRecipeGen::new);
		add(generator, output, registries, "polishing", CreatePolishingRecipeGen::new);
		add(generator, output, registries, "pressing", CreatePressingRecipeGen::new);
		add(generator, output, registries, "sequenced assembly", CreateSequencedAssemblyRecipeGen::new);
		add(generator, output, registries, "standard", CreateStandardRecipeGen::new);
		add(generator, output, registries, "washing", CreateWashingRecipeGen::new);
	}

	private static void add(DataGenerator generator, PackOutput output,
		CompletableFuture<HolderLookup.Provider> registries, String name, GeneratorFactory factory) {
		generator.addProvider(true, new GeneratorRunner(output, registries, name, factory));
	}

	@FunctionalInterface
	private interface GeneratorFactory {
		BaseRecipeProvider create(HolderLookup.Provider registries, RecipeOutput output);
	}

	private record GeneratorRunner(PackOutput output, CompletableFuture<HolderLookup.Provider> registries,
		String name, GeneratorFactory factory) implements DataProvider {
		@Override
		public CompletableFuture<?> run(CachedOutput cache) {
			return registries.thenCompose(provider -> {
				RecipeWriter writer = new RecipeWriter(output, provider, cache);
				factory.create(provider, writer).buildRecipes();
				return CompletableFuture.allOf(writer.saves.toArray(CompletableFuture[]::new));
			});
		}

		@Override
		public String getName() {
			return "Create " + name + " recipes";
		}
	}

	private static class RecipeWriter implements RecipeOutput {
		private final PackOutput.PathProvider recipes;
		private final PackOutput.PathProvider advancements;
		private final HolderLookup.Provider registries;
		private final CachedOutput cache;
		private final List<CompletableFuture<?>> saves = new ArrayList<>();

		RecipeWriter(PackOutput pack, HolderLookup.Provider registries, CachedOutput cache) {
			recipes = pack.createPathProvider(PackOutput.Target.DATA_PACK, "recipe");
			advancements = pack.createPathProvider(PackOutput.Target.DATA_PACK, "advancement");
			this.registries = registries;
			this.cache = cache;
		}

		@Override
		public Advancement.Builder advancement() {
			return Advancement.Builder.recipeAdvancement();
		}

		@Override
		public void accept(ResourceKey<Recipe<?>> id, Recipe<?> recipe, AdvancementHolder advancement, ICondition... conditions) {
			save(recipes, id.identifier(), Recipe.DIRECT_CODEC, recipe, conditions);
			if (advancement != null)
				save(advancements, advancement.id(), Advancement.CODEC, advancement.value(), conditions);
		}

		private <T> void save(PackOutput.PathProvider path, Identifier id, Codec<T> codec, T value, ICondition... conditions) {
			var conditionalCodec = ConditionalOps.createConditionalCodecWithConditions(codec);
			var json = conditionalCodec.encodeStart(registries.createSerializationContext(JsonOps.INSTANCE),
				Optional.of(new WithConditions<>(value, conditions))).getOrThrow();
			saves.add(DataProvider.saveStable(cache, json, path.json(id)));
		}

		@Override
		public <S> HolderGetter<S> lookup(ResourceKey<? extends Registry<? extends S>> key) {
			return registries.lookupOrThrow(key);
		}

		@Override
		public <S> Stream<Holder.Reference<S>> listContextElements(ResourceKey<? extends Registry<? extends S>> key) {
			return registries.lookupOrThrow(key).listElements();
		}
	}
}
