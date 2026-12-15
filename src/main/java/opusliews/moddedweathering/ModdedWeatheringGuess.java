package opusliews.moddedweathering;

import necesse.engine.registries.ItemRegistry;
import necesse.inventory.item.Item;
import necesse.inventory.item.placeableItem.objectItem.ObjectItem;
import necesse.inventory.item.placeableItem.tileItem.TileItem;
import necesse.inventory.recipe.Ingredient;
import necesse.inventory.recipe.Recipe;
import necesse.inventory.recipe.Recipes;
import necesse.level.gameObject.GameObject;
import necesse.level.gameTile.GameTile;
import opusliews.damage.MaterialWeatheringClassifier;
import opusliews.damage.WeatheringMaterialTier;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The automatic tier for an object or floor from another mod.
 * <p>
 * Only pieces a player can place get a tier, and only building pieces: anything built, including
 * crafting stations and machines, but not plants or natural landscaping. The built-in rules are tried
 * first, so pieces that already weathered before this table existed keep their tier. Then the main
 * material of the piece's recipe, then a material named in its ID.
 */
final class ModdedWeatheringGuess {
	/** Vanilla materials and the tier a piece mostly made of them gets. */
	private static final Map<String, Integer> materialTiers = new HashMap<>();

	static {
		putMaterials(0,
				"anylog", "oaklog", "sprucelog", "pinelog", "palmlog", "willowlog", "maplelog", "birchlog",
				"dryadlog", "deadwoodlog", "bamboo",
				// Dynamic Settlements' wood parts.
				"dsanyplank", "dsanyshaft", "woodenshaft", "oakplank", "spruceplank", "pineplank", "palmplank",
				"willowplank", "mapleplank", "birchplank", "dryadplank", "deadwoodplank", "bambooplank");
		putMaterials(1,
				"stone", "anystone", "sandstone", "swampstone", "snowstone", "granite", "clay", "brick");
		putMaterials(2,
				"deepstone", "obsidian", "copperbar", "ironbar", "goldbar", "ironplate", "ironshaft");
		putMaterials(3,
				"deepsnowstone", "deepswampstone", "deepsandstone", "basalt",
				"demonicbar", "ivybar", "tungstenbar", "quartz", "demonicplate", "tungstenplate");
		putMaterials(4,
				"glacialbar", "myceliumbar", "ancientfossilbar", "nightsteelbar", "spideritebar",
				"anygem", "amethyst", "sapphire", "emerald", "ruby", "topaz", "pearlescentdiamond",
				"ancientfossilplate", "spideriteplate");
	}

	/** Material words recognised in IDs of pieces without a recipe. */
	private static final Map<String, Integer> nameMaterialTiers = new HashMap<>();

	static {
		putNameMaterials(0,
				"wood", "wooden", "oak", "spruce", "pine", "palm", "willow", "maple", "birch", "dryad",
				"bamboo", "deadwood", "plank", "log");
		putNameMaterials(1,
				"stone", "sandstone", "swampstone", "snowstone", "granite", "brick", "clay", "cobbled", "cobblestone");
		putNameMaterials(2,
				"iron", "copper", "gold", "obsidian", "deepstone", "dungeon");
		putNameMaterials(3,
				"demonic", "tungsten", "ivy", "quartz", "basalt", "deepsnowstone", "deepswampstone", "deepsandstone");
		putNameMaterials(4,
				"glacial", "mycelium", "ancientfossil", "fossil", "nightsteel", "spiderite", "fallen", "pearlescent",
				"crystal", "amethyst", "sapphire", "emerald", "ruby", "topaz");
	}

	static final class Guess {
		final int tier;
		final String source;

		Guess(int tier, String source) {
			this.tier = tier;
			this.source = source;
		}
	}

	private ModdedWeatheringGuess() {
	}

	/**
	 * Whether a player can place this object: its item can be obtained and places this very object.
	 * The other tiles of multi-tile pieces and growth variants share the main piece's item, so they are
	 * left out; they follow the main piece (see {@link #getPlacedObject}).
	 */
	static boolean isPlaceable(GameObject object) {
		try {
			ObjectItem item = object.getObjectItem();
			return item != null && item.getObject() == object && ItemRegistry.isObtainable(item.getID());
		} catch (RuntimeException e) {
			return false;
		}
	}

	/** Whether a player can place this floor: its item can be obtained and places this very floor. */
	static boolean isPlaceable(GameTile tile) {
		try {
			TileItem item = tile.getTileItem();
			return item != null && item.getTile() == tile && ItemRegistry.isObtainable(item.getID());
		} catch (RuntimeException e) {
			return false;
		}
	}

	/** The object this object's item places: the main piece for extra tiles and variants, otherwise itself. */
	static GameObject getPlacedObject(GameObject object) {
		try {
			ObjectItem item = object.getObjectItem();
			GameObject placed = item == null ? null : item.getObject();
			return placed == null ? object : placed;
		} catch (RuntimeException e) {
			return object;
		}
	}

	static Guess guessObject(GameObject object) {
		if (!isBuildingObject(object)) return new Guess(ModdedWeathering.tierNone, ModdedWeathering.sourceNotBuilding);

		if (StationLines.isStation(object) && StationLines.isLastTier(object)) {
			return new Guess(WeatheringMaterialTier.LATE_GAME_MASONRY.getTier(), ModdedWeathering.sourceLastStation);
		}

		WeatheringMaterialTier rules = MaterialWeatheringClassifier.getBuiltInObjectTier(object);
		if (rules != null) return new Guess(rules.getTier(), ModdedWeathering.sourceRules);

		Integer recipeTier = guessFromRecipe(object.getObjectItem());
		if (recipeTier != null) return new Guess(recipeTier, ModdedWeathering.sourceRecipe);

		Integer nameTier = guessFromName(object.getStringID());
		if (nameTier != null) return new Guess(nameTier, ModdedWeathering.sourceName);

		return new Guess(ModdedWeathering.tierNone, ModdedWeathering.sourceUnknown);
	}

	/**
	 * Tier of a vanilla or Dynamic Settlements crafting station: the main material of its recipe, then a
	 * material named in its ID. Extra tiles follow the station their item places. Null if neither is known.
	 */
	static Integer guessStationTier(GameObject object) {
		GameObject placed = getPlacedObject(object);
		Integer tier = guessFromRecipe(placed.getObjectItem());
		return tier != null ? tier : guessFromName(placed.getStringID());
	}

	static Guess guessTile(GameTile tile) {
		if (!isBuildingTile(tile)) return new Guess(ModdedWeathering.tierNone, ModdedWeathering.sourceNotBuilding);

		Integer recipeTier = guessFromRecipe(tile.getTileItem());
		if (recipeTier != null) return new Guess(recipeTier, ModdedWeathering.sourceRecipe);

		Integer nameTier = guessFromName(tile.getStringID());
		if (nameTier != null) return new Guess(nameTier, ModdedWeathering.sourceName);

		return new Guess(ModdedWeathering.tierNone, ModdedWeathering.sourceUnknown);
	}

	/**
	 * Everything a player builds counts, including crafting stations and machines (other mods file
	 * machines under furniture, lighting or misc). Only plants and natural landscaping are left out;
	 * masonry still counts. Whether a piece really weathers then depends on finding its material.
	 */
	private static boolean isBuildingObject(GameObject object) {
		if (object == null || object.objectHealth <= 0 || object.isTree) return false;
		if (object.isWall || object.isDoor || object.isFence) return true;

		String[] category = object.itemCategoryTree;
		if (category == null || category.length < 2 || !"objects".equals(category[0])) return true;
		switch (category[1]) {
			case "seeds":
			case "crops":
			case "plants":
			case "trees":
			case "saplings":
				return false;
			case "landscaping":
				return isCategory(category, "objects", "landscaping", "masonry");
			default:
				return true;
		}
	}

	private static boolean isBuildingTile(GameTile tile) {
		return tile != null && tile.tileHealth > 0 && !tile.isLiquid && tile.isFloor
				&& !MaterialWeatheringClassifier.isSelfRecoveringTile(tile);
	}

	/** How much one unit of a material of each tier counts: a few rare bars outweigh a pile of logs. */
	private static final int[] tierWeights = {1, 2, 4, 8, 16};

	/**
	 * The tier of the recipe's main building material: the one with the most weight, amount times
	 * {@link #tierWeights}, so rarer materials count more. The higher tier wins a tie. Without any known
	 * material, a tier named by the crafting station it is made at (e.g. "demonic", "fallen").
	 */
	private static Integer guessFromRecipe(Item item) {
		if (item == null) return null;

		List<Recipe> recipes = Recipes.getRecipesFromResult(item.getID());
		if (recipes == null) return null;

		Integer techTier = null;
		for (Recipe recipe : recipes) {
			if (techTier == null && recipe.tech != null) techTier = guessFromName(recipe.tech.getStringID());

			// Known materials first; crafted ones only when the recipe has none, so they never outweigh them.
			Integer bestTier = getHeaviestTier(recipe, 0, false);
			if (bestTier == null) bestTier = getHeaviestTier(recipe, 0, true);
			if (bestTier != null) return bestTier;
		}
		// No known material: the crafting station often names the tier (e.g. made at the "fallen" anvil).
		if (techTier != null) return techTier;

		// Last, a piece made from another piece (a mossy barrel from a barrel) is made of the same material.
		if (piecesBeingGuessed.add(item.getStringID())) {
			try {
				for (Recipe recipe : recipes) {
					for (Ingredient ingredient : recipe.ingredients) {
						int ingredientID = ItemRegistry.getItemID(ingredient.ingredientStringID);
						Item ingredientItem = ingredientID < 0 ? null : ItemRegistry.getItem(ingredientID);
						if (!(ingredientItem instanceof ObjectItem) && !(ingredientItem instanceof TileItem)) continue;
						Integer tier = guessFromRecipe(ingredientItem);
						if (tier != null) return tier;
					}
				}
			} finally {
				piecesBeingGuessed.remove(item.getStringID());
			}
		}
		// Very last: how rare the mod's author made the materials it doesn't know.
		for (Recipe recipe : recipes) {
			Map<Integer, Integer> weightByTier = new HashMap<>();
			for (Ingredient ingredient : recipe.ingredients) {
				int ingredientID = ItemRegistry.getItemID(ingredient.ingredientStringID);
				Item ingredientItem = ingredientID < 0 ? null : ItemRegistry.getItem(ingredientID);
				if (ingredientItem == null || ingredientItem instanceof ObjectItem || ingredientItem instanceof TileItem) continue;
				Integer tier = getRarityTier(ingredientItem);
				if (tier == null) continue;
				weightByTier.merge(tier, ingredient.getIngredientAmount() * tierWeights[tier], Integer::sum);
			}
			Integer bestTier = getHeaviest(weightByTier);
			if (bestTier != null) return bestTier;
		}
		return null;
	}

	private static Integer getHeaviest(Map<Integer, Integer> weightByTier) {
		Integer bestTier = null;
		int bestWeight = 0;
		for (Map.Entry<Integer, Integer> entry : weightByTier.entrySet()) {
			int tier = entry.getKey();
			int weight = entry.getValue();
			if (bestTier == null || weight > bestWeight || (weight == bestWeight && tier > bestTier)) {
				bestTier = tier;
				bestWeight = weight;
			}
		}
		return bestTier;
	}

	/** Pieces whose recipe is being followed through another piece, so a recipe loop ends. */
	private static final java.util.Set<String> piecesBeingGuessed = java.util.Collections.synchronizedSet(new java.util.HashSet<>());

	/** How many crafted materials deep a recipe is followed: dyed stone made from stone, a core made from shards. */
	private static final int maxMaterialDepth = 2;
	/** Tiers of crafted materials found by following their own recipes; {@link #unknownTier} when none. */
	private static final Map<String, Integer> craftedMaterialTiers = new HashMap<>();
	private static final int unknownTier = -1;

	/**
	 * The tier of a recipe ingredient: from the known materials, else from its own recipe (other mods often
	 * make their pieces from their own materials, e.g. dyed stone crafted from stone).
	 */
	private static synchronized Integer getMaterialTier(String ingredientID, int depth) {
		Integer known = materialTiers.get(ingredientID);
		if (known != null) return known;

		Integer crafted = craftedMaterialTiers.get(ingredientID);
		if (crafted != null) return crafted == unknownTier ? null : crafted;
		if (depth >= maxMaterialDepth) return null;

		// Marked unknown first, so a recipe loop ends.
		craftedMaterialTiers.put(ingredientID, unknownTier);
		Integer tier = null;
		int itemID = ItemRegistry.getItemID(ingredientID);
		Item item = itemID < 0 ? null : ItemRegistry.getItem(itemID);
		// Only materials: a placeable piece in a recipe is the piece being upgraded, not what it is made of.
		boolean isPiece = item instanceof ObjectItem || item instanceof TileItem;
		List<Recipe> recipes = item == null || isPiece ? null : Recipes.getRecipesFromResult(itemID);
		if (recipes != null) {
			for (Recipe recipe : recipes) {
				tier = getHeaviestTier(recipe, depth + 1, false);
				if (tier == null) tier = getHeaviestTier(recipe, depth + 1, true);
				if (tier != null) break;
			}
		}
		craftedMaterialTiers.put(ingredientID, tier == null ? unknownTier : tier);
		return tier;
	}

	/** The tier each item rarity stands for, worked out from the known materials. Built on first use. */
	private static Map<Item.Rarity, Integer> rarityTiers;

	/**
	 * The tier of a material from its rarity alone. NORMAL is never used: it covers logs, stone and iron
	 * alike, and string or leather too. Each other rarity stands for the middle tier of the known materials
	 * with that rarity (rounded down), so the mapping follows the game's own items.
	 */
	private static Integer getRarityTier(Item item) {
		if (rarityTiers == null) {
			Map<Item.Rarity, List<Integer>> tiersByRarity = new HashMap<>();
			for (Map.Entry<String, Integer> material : materialTiers.entrySet()) {
				int id = ItemRegistry.getItemID(material.getKey());
				Item known = id < 0 ? null : ItemRegistry.getItem(id);
				if (known == null) continue;
				tiersByRarity.computeIfAbsent(getRarity(known), r -> new java.util.ArrayList<>()).add(material.getValue());
			}
			Map<Item.Rarity, Integer> result = new HashMap<>();
			for (Map.Entry<Item.Rarity, List<Integer>> entry : tiersByRarity.entrySet()) {
				if (entry.getKey() == Item.Rarity.NORMAL) continue;
				List<Integer> tiers = entry.getValue();
				java.util.Collections.sort(tiers);
				result.put(entry.getKey(), tiers.get((tiers.size() - 1) / 2));
			}
			rarityTiers = result;
		}
		Item.Rarity rarity = getRarity(item);
		Integer tier = rarityTiers.get(rarity);
		if (tier != null) return tier;
		// Rarer than any known material.
		if (rarity != null && rarity.ordinal() > Item.Rarity.RARE.ordinal() && rarity != Item.Rarity.QUEST) {
			return WeatheringMaterialTier.LATE_GAME_MASONRY.getTier();
		}
		return null;
	}

	private static Item.Rarity getRarity(Item item) {
		try {
			return item.getRarity(new necesse.inventory.InventoryItem(item));
		} catch (RuntimeException e) {
			return null;
		}
	}

	private static Integer getHeaviestTier(Recipe recipe, int depth, boolean crafted) {
		Map<Integer, Integer> weightByTier = new HashMap<>();
		for (Ingredient ingredient : recipe.ingredients) {
			Integer tier = crafted
					? getMaterialTier(ingredient.ingredientStringID, depth)
					: materialTiers.get(ingredient.ingredientStringID);
			if (tier == null) continue;
			weightByTier.merge(tier, ingredient.getIngredientAmount() * tierWeights[tier], Integer::sum);
		}
		return getHeaviest(weightByTier);
	}

	/** Words naming the kind of piece, removed from the end of an ID part before looking for its material. */
	private static final String[] pieceWords = {
			"wall", "walls", "door", "doors", "floor", "floors", "tile", "tiles", "column", "pillar", "object",
			"fence", "gate", "block", "blocks", "stairs", "window", "platform", "path"
	};

	/** "bluebrickwall" becomes "bluebrick", "redwoodfloortile" becomes "redwood". */
	private static String stripPieceWords(String part) {
		boolean changed = true;
		while (changed) {
			changed = false;
			for (String word : pieceWords) {
				if (part.length() > word.length() && part.endsWith(word)) {
					part = part.substring(0, part.length() - word.length());
					changed = true;
				}
			}
		}
		return part;
	}

	/**
	 * For pieces without a recipe (often made by upgrading another piece): the tier of a material named
	 * in the ID, e.g. "vdgmana_tungsten_forge". Each part of the ID must start or end with the material
	 * word, also once words like "wall" are removed from its end ("bluebrickwall"), so "environment" does not
	 * count as iron; the longest matching word wins.
	 */
	private static Integer guessFromName(String stringID) {
		if (stringID == null) return null;

		Integer bestTier = null;
		int bestLength = 0;
		for (String part : stringID.toLowerCase(java.util.Locale.ROOT).split("[^a-z]+")) {
			if (part.isEmpty()) continue;
			for (Map.Entry<String, Integer> word : nameMaterialTiers.entrySet()) {
				String material = word.getKey();
				if (material.length() <= bestLength) continue;
				if (part.startsWith(material) || part.endsWith(material) || stripPieceWords(part).endsWith(material)) {
					bestTier = word.getValue();
					bestLength = material.length();
				}
			}
		}
		return bestTier;
	}

	private static boolean isCategory(String[] category, String... expected) {
		if (category == null || category.length < expected.length) return false;
		for (int i = 0; i < expected.length; i++) {
			if (!expected[i].equals(category[i])) return false;
		}
		return true;
	}

	private static void putNameMaterials(int tier, String... words) {
		for (String word : words) nameMaterialTiers.put(word, tier);
	}

	private static void putMaterials(int tier, String... ids) {
		for (String id : ids) materialTiers.put(id, tier);
	}
}
