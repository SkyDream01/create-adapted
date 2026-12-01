package com.simibubi.create.foundation.data;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.google.common.collect.ImmutableSet;

import org.jetbrains.annotations.ApiStatus;

import com.google.common.collect.HashMultimap;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Multimap;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.simibubi.create.Create;
import com.simibubi.create.foundation.data.recipe.Mods;
import com.simibubi.create.foundation.mixin.accessor.ConcretePowderBlockAccessor;
import com.simibubi.create.foundation.pack.DynamicPack;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagFile;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ConcretePowderBlock;

@ApiStatus.Internal
public class RuntimeDataGenerator {
	// (1. variant_prefix, optional, can be null)stripped_(2. wood name)(3. type)(4. empty group)endofline
	private static final Pattern STRIPPED_WOODS_PREFIX_REGEX = Pattern.compile("(\\w*)??stripped_(\\w*)(_log|_wood|_stem|_hyphae|_block|(?<!_)wood)()$");
	// (1. wood name)(2. type)(3. variant_suffix, optional)_stripped(4. 2nd variant_suffix, optional)
	private static final Pattern STRIPPED_WOOD_SUFFIX_REGEX = Pattern.compile("(\\w*)(_log|_wood|_stem|_hyphae|_block|(?<!_)wood)(\\w*)_stripped(\\w*)");
	// startofline(not preceded by stripped_)(1. wood_name)(2. type)(3. (4. variant suffix), optional, that doesn't end in _stripped, can be null)endofline
	private static final Pattern NON_STRIPPED_WOODS_REGEX = Pattern.compile("^(?!stripped_)([a-z_]+)(_log|_wood|_stem|_hyphae|(?<!bioshroom)_block)(([a-z_]+)(?<!_stripped))?$");
	private static final Map<Identifier, Identifier> MISMATCHED_WOOD_NAMES = ImmutableMap.<Identifier, Identifier>builder()
		.put(Mods.ARS_N.asResource("blue_archwood"), Mods.ARS_N.asResource("archwood")) // Generate recipes for planks -> everything else
		//.put(Mods.UUE.asResource("chorus_cane"), Mods.UUE.asResource("chorus_nest")) // Has a weird setup with both normal and stripped planks, that it already provides cutting recipes for
		.put(Mods.DD.asResource("blooming"), Mods.DD.asResource("bloom"))
		.build();
	// e.g. quark:azalea_planks_stairs, botania:livingwood_planks_slab
	private static final Set<String> USES_PLANKS_IN_STAIRS_OR_SLAB_ID = ImmutableSet.<String>builder()
		.add(Mods.Q.getId())
		.add(Mods.BTN.getId())
		.build();

	private final Multimap<Identifier, TagEntry> tags = HashMultimap.create();
	private final Map<Identifier, JsonElement> recipes = new HashMap<>();

	public static void insertIntoPack(DynamicPack dynamicPack) {
		RuntimeDataGenerator generator = new RuntimeDataGenerator();
		for (Identifier itemId : BuiltInRegistries.ITEM.keySet()) {
			generator.cuttingRecipes(itemId);
			generator.washingRecipes(itemId);
		}

		Create.LOGGER.info("Created {} recipes which will be injected into the game", generator.recipes.size());
		generator.recipes.forEach(dynamicPack::put);

		Create.LOGGER.info("Created {} tags which will be injected into the game", generator.tags.size());
		for (Map.Entry<Identifier, Collection<TagEntry>> tag : generator.tags.asMap().entrySet()) {
			TagFile tagFile = new TagFile(new ArrayList<>(tag.getValue()), false);
			dynamicPack.put(tag.getKey().withPrefix("tags/item/"), TagFile.CODEC.encodeStart(JsonOps.INSTANCE, tagFile).getOrThrow());
		}
	}

	// logs/woods -> stripped variants
	// logs/woods both stripped and non stripped -> planks
	// planks -> stairs, slabs, fences, fence gates, doors, trapdoors, pressure plates, buttons and signs
	private void cuttingRecipes(Identifier itemId) {
		String path = itemId.getPath();

		Matcher match = STRIPPED_WOODS_PREFIX_REGEX.matcher(path);
		boolean hasFoundMatch = match.find();
		boolean strippedInPrefix = hasFoundMatch;

		if (!hasFoundMatch) {
			match = STRIPPED_WOOD_SUFFIX_REGEX.matcher(path);
			hasFoundMatch = match.find();
		}

		// Last ditch attempt. Try to find logs without stripped variants
		boolean noStrippedVariant = false;
		if (!hasFoundMatch && !BuiltInRegistries.ITEM.containsKey(itemId.withPrefix("stripped_"))
			&& !BuiltInRegistries.ITEM.containsKey(itemId.withSuffix("_stripped"))) {
			match = NON_STRIPPED_WOODS_REGEX.matcher(path);
			hasFoundMatch = match.find();
			noStrippedVariant = true;
		}

		if (hasFoundMatch) {
			String prefix = strippedInPrefix && match.group(1) != null ? match.group(1) : "";
			String suffix = !strippedInPrefix && !noStrippedVariant ? match.group(3) + match.group(4) : "";
			String type = match.group(strippedInPrefix ? 3 : 2);
			Identifier matchedName = itemId.withPath(match.group(strippedInPrefix ? 2 : 1));
			// re-add 'wood' to wood types such as Botania's livingwood
			Identifier base = matchedName.withSuffix(type.equals("wood") ? "wood" : "");
			base = MISMATCHED_WOOD_NAMES.getOrDefault(base, base);
			Identifier nonStrippedId = matchedName.withSuffix(type).withPrefix(prefix).withSuffix(suffix);
			Identifier planksId = base.withSuffix("_planks");
			boolean usesPlanksForStairsOrSlabs = USES_PLANKS_IN_STAIRS_OR_SLAB_ID.contains(base.getNamespace());
			Identifier stairsId = base.withSuffix(usesPlanksForStairsOrSlabs ? "_planks_stairs" : "_stairs");
			Identifier slabId = base.withSuffix(usesPlanksForStairsOrSlabs ? "_planks_slab" : "_slab");
			Identifier fenceId = base.withSuffix("_fence");
			Identifier fenceGateId = base.withSuffix("_fence_gate");
			Identifier doorId = base.withSuffix("_door");
			Identifier trapdoorId = base.withSuffix("_trapdoor");
			Identifier pressurePlateId = base.withSuffix("_pressure_plate");
			Identifier buttonId = base.withSuffix("_button");
			Identifier signId = base.withSuffix("_sign");
			// Bamboo, GotD whistlecane
			int planksCount = type.contains("block") ? 3 : 6;

			if (!noStrippedVariant) {
				// Catch mods like JNE that have a non-stripped log prefixed but not the stripped log
				if (BuiltInRegistries.ITEM.containsKey(nonStrippedId)) {
					simpleWoodRecipe(nonStrippedId, itemId);
				}
				simpleWoodRecipe(itemId, planksId, planksCount);
			} else if (BuiltInRegistries.ITEM.containsKey(planksId)) {
				Identifier tag = Create.asResource("runtime_generated/compat/" + itemId.getNamespace() + "/" + base.getPath());
				insertIntoTag(tag, itemId);

				addRecipe("cutting", tag.withPrefix("tag_"), "#" + tag, planksId, planksCount, 50);
			}

			if (!path.contains("_wood") && !path.contains("_hyphae") && BuiltInRegistries.ITEM.containsKey(planksId)) {
				simpleWoodRecipe(planksId, stairsId);
				simpleWoodRecipe(planksId, slabId, 2);
				simpleWoodRecipe(planksId, fenceId);
				simpleWoodRecipe(planksId, fenceGateId);
				simpleWoodRecipe(planksId, doorId);
				simpleWoodRecipe(planksId, trapdoorId);
				simpleWoodRecipe(planksId, pressurePlateId);
				simpleWoodRecipe(planksId, buttonId);
				simpleWoodRecipe(planksId, signId);
			}
		}
	}

	private void washingRecipes(Identifier itemId) {
		Block block = BuiltInRegistries.BLOCK.getValue(itemId);
		if (block instanceof ConcretePowderBlock concretePowderBlock) {
			Block concreteBlock = ((ConcretePowderBlockAccessor) concretePowderBlock).create$getConcrete();
			Identifier output = BuiltInRegistries.BLOCK.getKey(concreteBlock);
			if (BuiltInRegistries.ITEM.containsKey(output))
				addRecipe("splashing", itemId, itemId.toString(), output, 1, 0);
		}
	}

	private void insertIntoTag(Identifier tag, Identifier itemId) {
		if (BuiltInRegistries.ITEM.containsKey(itemId))
			tags.put(tag, TagEntry.optionalElement(itemId));
	}

	private void simpleWoodRecipe(Identifier inputId, Identifier outputId) {
		simpleWoodRecipe(inputId, outputId, 1);
	}

	private void simpleWoodRecipe(Identifier inputId, Identifier outputId, int amount) {
		if (BuiltInRegistries.ITEM.containsKey(inputId) && BuiltInRegistries.ITEM.containsKey(outputId))
			addRecipe("cutting", inputId, inputId.toString(), outputId, amount, 50);
	}

	private void addRecipe(String type, Identifier input, String ingredient, Identifier output, int amount, int duration) {
		JsonObject recipe = new JsonObject();
		recipe.addProperty("type", Create.asResource(type).toString());
		JsonArray ingredients = new JsonArray();
		ingredients.add(ingredient);
		recipe.add("ingredients", ingredients);
		if (duration > 0)
			recipe.addProperty("processing_time", duration);

		JsonObject result = new JsonObject();
		result.addProperty("id", output.toString());
		if (amount != 1)
			result.addProperty("count", amount);
		JsonArray results = new JsonArray();
		results.add(result);
		recipe.add("results", results);

		Identifier id = Create.asResource("recipe/" + type + "/runtime_generated/compat/" + input.getNamespace()
			+ "/" + input.getPath() + "_to_" + output.getPath());
		recipes.put(id, recipe);
	}
}
