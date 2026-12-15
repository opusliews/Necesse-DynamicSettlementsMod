package opusliews.moddedweathering;

import necesse.engine.registries.ObjectRegistry;
import necesse.inventory.item.placeableItem.objectItem.ObjectItem;
import necesse.inventory.recipe.Ingredient;
import necesse.inventory.recipe.Recipe;
import necesse.inventory.recipe.Recipes;
import necesse.level.gameObject.GameObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Crafting station lines (e.g. iron, demonic, tungsten and fallen anvils). The last tier of every line is
 * immune to weathering; a station without upgrades is a line of its own, so it is its own last tier.
 * <p>
 * Stations are in the same line when their IDs name the same station once tier words are removed
 * ("demonicanvil" and "fallenanvil" are both "anvil", "vdgmana_tungsten_forge" is "forge"), or when one is
 * an ingredient of the other (an upgrade recipe). Includes the stations of every mod, so installing a mod
 * that adds upgrades can move the last tier of a line.
 */
final class StationLines {
	/** Words removed from station IDs: tier words, plus station variants that are not upgrades of their own. */
	private static final Set<String> tierWords = new HashSet<>(Arrays.asList(
			"wood", "wooden", "oak", "spruce", "pine", "palm", "willow", "maple", "birch", "dryad", "bamboo", "deadwood",
			"stone", "granite", "brick", "iron", "copper", "gold", "obsidian", "deepstone",
			"demonic", "tungsten", "ivy", "quartz", "basalt",
			"glacial", "mycelium", "ancientfossil", "fossil", "nightsteel", "spiderite", "fallen", "pearlescent",
			"void", "caveglow", "crude", "burned"
	));

	/** Station names that belong to another line (Dynamic Settlements' crushing mills upgrade the grain mill). */
	private static final Map<String, String> lineAliases = new HashMap<>();

	static {
		lineAliases.put("crushingmill", "grainmill");
	}

	/** Shortest line name another station's name may end with to join it, so "table" alone joins nothing. */
	private static final int minJoinedNameLength = 5;

	/** Object string IDs of the stations that are the last tier of their line. Built on first use. */
	private static volatile Set<String> lastTierStations;

	private StationLines() {
	}

	static boolean isStation(GameObject object) {
		String[] category = object == null ? null : object.itemCategoryTree;
		return category != null && category.length >= 2 && "objects".equals(category[0]) && "craftingstations".equals(category[1]);
	}

	/** Whether this station (or the station its extra tile belongs to) is the last tier of its line. */
	static boolean isLastTier(GameObject object) {
		Set<String> last = lastTierStations;
		if (last == null) last = build();
		return last.contains(ModdedWeatheringGuess.getPlacedObject(object).getStringID());
	}

	private static synchronized Set<String> build() {
		if (lastTierStations != null) return lastTierStations;

		List<GameObject> stations = new ArrayList<>();
		for (GameObject object : ObjectRegistry.getObjects()) {
			if (object != null && isStation(object) && ModdedWeatheringGuess.isPlaceable(object)) stations.add(object);
		}

		// Group by line name, then join lines linked by upgrade recipes.
		Map<String, String> lineOf = new HashMap<>();
		for (GameObject station : stations) lineOf.put(station.getStringID(), lineName(station.getStringID()));

		UnionFind lines = new UnionFind();
		for (GameObject station : stations) lines.add(lineOf.get(station.getStringID()));
		// A name ending with another line's name joins it: "decotechanvil" is an anvil.
		Set<String> names = new HashSet<>(lineOf.values());
		for (String name : names) {
			for (String other : names) {
				if (other.length() >= minJoinedNameLength && name.length() > other.length() && name.endsWith(other)) lines.union(name, other);
			}
		}
		for (GameObject station : stations) {
			ObjectItem item = station.getObjectItem();
			List<Recipe> recipes = Recipes.getRecipesFromResult(item.getID());
			if (recipes == null) continue;
			for (Recipe recipe : recipes) {
				for (Ingredient ingredient : recipe.ingredients) {
					String from = lineOf.get(ingredient.ingredientStringID);
					if (from != null) lines.union(from, lineOf.get(station.getStringID()));
				}
			}
		}

		// The last tier is the highest tier in each line; stations with an unknown tier only win a line of their own.
		Map<String, Integer> bestTier = new HashMap<>();
		Map<String, Integer> tiers = new HashMap<>();
		for (GameObject station : stations) {
			Integer guess = ModdedWeatheringGuess.guessStationTier(station);
			int tier = guess == null ? -1 : guess;
			tiers.put(station.getStringID(), tier);
			bestTier.merge(lines.find(lineOf.get(station.getStringID())), tier, Math::max);
		}

		Set<String> last = new HashSet<>();
		for (GameObject station : stations) {
			String id = station.getStringID();
			if (tiers.get(id).equals(bestTier.get(lines.find(lineOf.get(id))))) last.add(id);
		}

		lastTierStations = last;
		return last;
	}

	/** The station a station ID names, without tier words: "vdgmana_tungsten_forge" is "forge". */
	static String lineName(String stringID) {
		List<String> parts = new ArrayList<>(Arrays.asList(stringID.toLowerCase(Locale.ROOT).split("[^a-z]+")));
		parts.removeIf(String::isEmpty);
		// "modprefix_tier_station": the first part names the mod, not the station.
		if (parts.size() >= 3) parts.remove(0);

		StringBuilder name = new StringBuilder();
		for (String part : parts) {
			String stripped = stripTierWords(part);
			if (!stripped.isEmpty()) name.append(stripped);
		}
		String line = name.length() == 0 ? stringID : name.toString();
		for (String suffix : new String[]{"object", "duo"}) {
			if (line.length() > suffix.length() && line.endsWith(suffix)) line = line.substring(0, line.length() - suffix.length());
		}
		return lineAliases.getOrDefault(line, line);
	}

	/** Removes tier words from the start of a part: "demonicanvil" becomes "anvil". */
	private static String stripTierWords(String part) {
		boolean changed = true;
		while (changed && !part.isEmpty()) {
			changed = false;
			for (String word : tierWords) {
				if (part.length() > word.length() && part.startsWith(word)) {
					part = part.substring(word.length());
					changed = true;
					break;
				}
				if (part.equals(word)) return "";
			}
		}
		return part;
	}

	private static final class UnionFind {
		private final Map<String, String> parent = new HashMap<>();

		void add(String value) {
			parent.putIfAbsent(value, value);
		}

		String find(String value) {
			String root = value;
			while (!parent.get(root).equals(root)) root = parent.get(root);
			parent.put(value, root);
			return root;
		}

		void union(String a, String b) {
			add(a);
			add(b);
			parent.put(find(a), find(b));
		}
	}
}
