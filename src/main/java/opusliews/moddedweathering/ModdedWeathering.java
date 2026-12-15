package opusliews.moddedweathering;

import necesse.engine.GameEventListener;
import necesse.engine.GameEvents;
import necesse.engine.GlobalData;
import necesse.engine.commands.CommandsManager;
import necesse.engine.commands.PermissionLevel;
import necesse.engine.events.ServerClientConnectedEvent;
import necesse.engine.events.ServerStartEvent;
import necesse.engine.modLoader.LoadedMod;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;
import necesse.engine.registries.ObjectRegistry;
import necesse.engine.registries.PacketRegistry;
import necesse.engine.registries.TileRegistry;
import necesse.level.gameObject.GameObject;
import necesse.level.gameTile.GameTile;
import necesse.level.maps.Level;
import opusliews.damage.WeatheringLevelData;
import opusliews.damage.WeatheringMaterialTier;
import opusliews.logging.Logging;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Weathering for objects and floors added by other mods.
 * <p>
 * The built-in rules only know vanilla and Dynamic Settlements content. Every object and floor another mod
 * registers gets an entry here instead: its tier is guessed automatically (built-in rules, then its recipe),
 * and the server owner can change it in game with {@code /dsweathering}. Entries live in one file per game
 * installation, which the mod writes itself; nobody has to edit it by hand.
 * <p>
 * The server decides: clients receive the server's table when they join and whenever it changes.
 */
public final class ModdedWeathering {
	public static final String dynamicSettlementsModID = "opusliews.dynamicsettlements";
	public static final String fileName = "dynamicsettlements-modded-weathering.tsv";

	public static final String typeObject = "object";
	public static final String typeTile = "tile";

	/** Tier value for "never weathers". Tiers 0..4 match {@link WeatheringMaterialTier}. */
	public static final int tierNone = -1;
	/** Only used by the window and the set packet: go back to the automatic tier. */
	public static final int tierAutomatic = -2;

	public static final String sourceRules = "rules";
	public static final String sourceRecipe = "recipe";
	public static final String sourceWall = "wall";
	public static final String sourceName = "name";
	public static final String sourceFence = "fence";
	public static final String sourceLastStation = "laststation";
	public static final String sourceUnknown = "unknown";
	public static final String sourceNotBuilding = "notbuilding";
	public static final String sourceOwner = "owner";

	/** Object and tile string IDs registered by other mods, with that mod's display name. */
	private static final Map<String, String> objectSourceMods = new ConcurrentHashMap<>();
	private static final Map<String, String> tileSourceMods = new ConcurrentHashMap<>();

	/** The active table, keyed by {@link #key(String, String)}. Replaced as a whole, never edited in place. */
	private static volatile Map<String, Entry> entries = Collections.emptyMap();

	/** Lines of the file for mods that are not installed now, kept so their owner choices are not lost. */
	private static final Map<String, String> uninstalledLines = new LinkedHashMap<>();

	private ModdedWeathering() {
	}

	public static final class Entry {
		public final String type;
		public final String id;
		public final String mod;
		/** The tier in effect: tierNone or 0..4. */
		public final int tier;
		/** Where {@link #tier} comes from: one of the source constants. */
		public final String source;
		/** What the automatic guess would be, shown in the window next to an owner choice. */
		public final int autoTier;
		public final String autoSource;

		public Entry(String type, String id, String mod, int tier, String source, int autoTier, String autoSource) {
			this.type = type;
			this.id = id;
			this.mod = mod;
			this.tier = tier;
			this.source = source;
			this.autoTier = autoTier;
			this.autoSource = autoSource;
		}

		public boolean isOwnerSet() {
			return sourceOwner.equals(source);
		}

		public boolean isBuildingPiece() {
			return !sourceNotBuilding.equals(autoSource);
		}
	}

	// ---- Registration ---------------------------------------------------------------------------------------

	public static void registerContent() {
		CommandsManager.registerServerCommand(new ModdedWeatheringCommand());
		PacketRegistry.registerPacket(PacketModdedWeatheringSync.class);
		PacketRegistry.registerPacket(PacketModdedWeatheringSet.class);

		GameEvents.addListener(ServerStartEvent.class, new GameEventListener<ServerStartEvent>() {
			@Override
			public void onEvent(ServerStartEvent event) {
				loadForServer();
			}
		});

		GameEvents.addListener(ServerClientConnectedEvent.class, new GameEventListener<ServerClientConnectedEvent>() {
			@Override
			public void onEvent(ServerClientConnectedEvent event) {
				if (event.client != null) {
					event.client.sendPacket(new PacketModdedWeatheringSync(getEntries(), false));
				}
			}
		});
	}

	/** Called by the registry patches for every object another mod registers. */
	public static void onObjectRegistered(String stringID) {
		String mod = getRunningOtherModName();
		if (mod != null && stringID != null) objectSourceMods.put(stringID, mod);
	}

	/** Called by the registry patches for every tile another mod registers. */
	public static void onTileRegistered(String stringID) {
		String mod = getRunningOtherModName();
		if (mod != null && stringID != null) tileSourceMods.put(stringID, mod);
	}

	private static String getRunningOtherModName() {
		LoadedMod mod = LoadedMod.getRunningMod();
		if (mod == null || dynamicSettlementsModID.equals(mod.id)) return null;
		return mod.name != null && !mod.name.isEmpty() ? mod.name : mod.id;
	}

	// ---- Lookups used by the weathering classifier ----------------------------------------------------------

	public static boolean isOtherModObject(String stringID) {
		return objectSourceMods.containsKey(stringID);
	}

	public static boolean isOtherModTile(String stringID) {
		return tileSourceMods.containsKey(stringID);
	}

	public static WeatheringMaterialTier getObjectTier(String stringID) {
		Entry entry = entries.get(key(typeObject, stringID));
		if (entry != null) return toMaterialTier(entry);

		// Extra tiles of multi-tile pieces and growth variants are not in the table: they follow the
		// piece their item places.
		String placedID = placedObjectIDs.computeIfAbsent(stringID, ModdedWeathering::findPlacedObjectID);
		if (placedID.equals(stringID)) return null;
		if (isOtherModObject(placedID)) return toMaterialTier(entries.get(key(typeObject, placedID)));
		return opusliews.damage.MaterialWeatheringClassifier.getBuiltInObjectTier(ObjectRegistry.getObject(placedID));
	}

	/** Extra-tile and variant object IDs, mapped to the ID of the piece their item places. */
	private static final Map<String, String> placedObjectIDs = new ConcurrentHashMap<>();

	private static String findPlacedObjectID(String stringID) {
		try {
			GameObject object = ObjectRegistry.getObject(stringID);
			return object == null ? stringID : ModdedWeatheringGuess.getPlacedObject(object).getStringID();
		} catch (RuntimeException e) {
			return stringID;
		}
	}

	public static WeatheringMaterialTier getTileTier(String stringID) {
		return toMaterialTier(entries.get(key(typeTile, stringID)));
	}

	private static WeatheringMaterialTier toMaterialTier(Entry entry) {
		if (entry == null || entry.tier < 0) return null;
		WeatheringMaterialTier[] tiers = WeatheringMaterialTier.values();
		return entry.tier < tiers.length ? tiers[entry.tier] : null;
	}

	/** Cached tiers of vanilla and Dynamic Settlements crafting stations; tierNone when not known. */
	private static final Map<String, Integer> builtInStationTiers = new ConcurrentHashMap<>();

	/**
	 * Crafting stations of vanilla and Dynamic Settlements weather too. The last tier of each station line is
	 * immune (see {@link StationLines}); the others get the same guess as other mods' pieces (recipe, then a
	 * material in the ID). Computed once per station.
	 */
	public static WeatheringMaterialTier getBuiltInStationTier(GameObject object) {
		Integer tier = builtInStationTiers.get(object.getStringID());
		if (tier == null) {
			// The last tier of every station line is immune; the others weather by their material.
			Integer guess = StationLines.isLastTier(object)
					? Integer.valueOf(WeatheringMaterialTier.LATE_GAME_MASONRY.getTier())
					: ModdedWeatheringGuess.guessStationTier(object);
			tier = guess == null ? tierNone : guess;
			builtInStationTiers.put(object.getStringID(), tier);
		}
		WeatheringMaterialTier[] tiers = WeatheringMaterialTier.values();
		return tier >= 0 && tier < tiers.length ? tiers[tier] : null;
	}

	public static Collection<Entry> getEntries() {
		return entries.values();
	}

	static String key(String type, String id) {
		return type + ":" + id;
	}

	// ---- Server side: building, saving and changing the table ------------------------------------------------

	/** Builds the table for every object and floor of the installed mods, keeping the owner's earlier choices. */
	public static synchronized void loadForServer() {
		Map<String, String[]> fileLines = readFile();
		Map<String, Entry> table = new LinkedHashMap<>();

		List<String> objectIDs = new ArrayList<>(objectSourceMods.keySet());
		Collections.sort(objectIDs);
		for (String id : objectIDs) {
			GameObject object = ObjectRegistry.getObject(id);
			// Only pieces a player can place: parts of multi-tile objects and the like are left out.
			if (object == null || !ModdedWeatheringGuess.isPlaceable(object)) continue;
			ModdedWeatheringGuess.Guess guess = ModdedWeatheringGuess.guessObject(object);
			table.put(key(typeObject, id), withOwnerChoice(typeObject, id, objectSourceMods.get(id), guess, fileLines));
		}

		List<String> tileIDs = new ArrayList<>(tileSourceMods.keySet());
		Collections.sort(tileIDs);
		for (String id : tileIDs) {
			GameTile tile = TileRegistry.getTile(id);
			if (tile == null || !ModdedWeatheringGuess.isPlaceable(tile)) continue;
			ModdedWeatheringGuess.Guess guess = ModdedWeatheringGuess.guessTile(tile);
			table.put(key(typeTile, id), withOwnerChoice(typeTile, id, tileSourceMods.get(id), guess, fileLines));
		}

		inheritWallTiersForDoors(table, fileLines);

		// Keep lines only for pieces that do not exist now (their mod is not installed), so owner choices
		// come back with the mod. Pieces that exist but are no longer listed (e.g. extra tiles) are dropped.
		uninstalledLines.clear();
		for (Map.Entry<String, String[]> line : fileLines.entrySet()) {
			if (table.containsKey(line.getKey())) continue;
			String[] columns = line.getValue();
			if (isRegistered(columns[0], columns[1])) continue;
			uninstalledLines.put(line.getKey(), String.join("\t", columns));
		}

		entries = Collections.unmodifiableMap(table);
		writeFile();
		if (Logging.logEnabled) {
			Logging.logMessage("[ModdedWeathering] Loaded " + table.size() + " objects and floors from other mods, file " + getFile());
		}
	}

	/**
	 * Doors and gates usually have no recipe of their own. One the guess could not place takes the
	 * automatic tier of the piece it belongs to: "xyzdoor" follows "xyzwall" (like the built-in rules do for
	 * vanilla doors) and "xyzgate" follows "xyz" (e.g. "manafencegate" follows "manafence").
	 */
	private static void inheritWallTiersForDoors(Map<String, Entry> table, Map<String, String[]> fileLines) {
		for (Map.Entry<String, Entry> item : new ArrayList<>(table.entrySet())) {
			Entry piece = item.getValue();
			if (!typeObject.equals(piece.type) || !sourceUnknown.equals(piece.autoSource)) continue;

			String ownerID;
			String source;
			if (piece.id.endsWith("door")) {
				ownerID = piece.id.substring(0, piece.id.length() - "door".length()) + "wall";
				source = sourceWall;
			} else if (piece.id.endsWith("gate")) {
				ownerID = piece.id.substring(0, piece.id.length() - "gate".length());
				source = sourceFence;
			} else {
				continue;
			}

			Entry owner = table.get(key(typeObject, ownerID));
			if (owner == null || owner.autoTier < 0) continue;

			ModdedWeatheringGuess.Guess guess = new ModdedWeatheringGuess.Guess(owner.autoTier, source);
			item.setValue(withOwnerChoice(piece.type, piece.id, piece.mod, guess, fileLines));
		}
	}

	private static boolean isRegistered(String type, String id) {
		try {
			return typeObject.equals(type) ? ObjectRegistry.getObjectID(id) >= 0 : TileRegistry.getTileID(id) >= 0;
		} catch (RuntimeException e) {
			return false;
		}
	}

	private static Entry withOwnerChoice(String type, String id, String mod, ModdedWeatheringGuess.Guess guess, Map<String, String[]> fileLines) {
		String[] line = fileLines.get(key(type, id));
		if (line != null && line.length > 3 && sourceOwner.equals(line[3])) {
			Integer ownerTier = parseTier(line[2]);
			if (ownerTier != null) return new Entry(type, id, mod, ownerTier, sourceOwner, guess.tier, guess.source);
		}
		return new Entry(type, id, mod, guess.tier, guess.source, guess.tier, guess.source);
	}

	/**
	 * Applies the server owner's choice for one object or floor: a tier, {@link #tierNone}, or
	 * {@link #tierAutomatic} to go back to the guess. Saves the file, updates every client and
	 * re-registers what is placed in the loaded parts of the world.
	 */
	public static synchronized boolean applyOwnerChoice(Server server, String type, String id, int value) {
		String key = key(type, id);
		Entry old = entries.get(key);
		if (old == null || value < tierAutomatic || value >= WeatheringMaterialTier.values().length) return false;

		Entry updated = value == tierAutomatic
				? new Entry(type, id, old.mod, old.autoTier, old.autoSource, old.autoTier, old.autoSource)
				: new Entry(type, id, old.mod, value, sourceOwner, old.autoTier, old.autoSource);

		Map<String, Entry> table = new LinkedHashMap<>(entries);
		table.put(key, updated);
		entries = Collections.unmodifiableMap(table);
		writeFile();

		if (server != null) {
			server.network.sendToAllClients(new PacketModdedWeatheringSync(getEntries(), false));
			for (Level level : server.world.levelManager.getLoadedLevels()) {
				WeatheringLevelData data = WeatheringLevelData.get(level, false);
				if (data != null) data.rescanLoadedRegions();
			}
		}
		if (Logging.logEnabled) {
			Logging.logMessage("[ModdedWeathering] " + type + " " + id + " set to " + tierToText(updated.tier) + " (" + updated.source + ")");
		}
		return true;
	}

	/** Clients only: replaces the table with the server's. */
	static synchronized void applyFromServer(List<Entry> received) {
		Map<String, Entry> table = new LinkedHashMap<>();
		for (Entry entry : received) table.put(key(entry.type, entry.id), entry);
		entries = Collections.unmodifiableMap(table);
	}

	public static boolean isOwner(ServerClient client) {
		return client != null && client.getPermissionLevel() != null
				&& client.getPermissionLevel().getLevel() >= PermissionLevel.OWNER.getLevel();
	}

	// ---- File -----------------------------------------------------------------------------------------------

	public static File getFile() {
		return new File(GlobalData.cfgPath(), fileName);
	}

	private static Map<String, String[]> readFile() {
		Map<String, String[]> lines = new LinkedHashMap<>();
		File file = getFile();
		if (!file.isFile()) return lines;

		try (BufferedReader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
			String line;
			while ((line = reader.readLine()) != null) {
				if (line.isEmpty() || line.startsWith("#")) continue;
				String[] columns = line.split("\t", -1);
				if (columns.length < 4) continue;
				lines.put(key(columns[0], columns[1]), columns);
			}
		} catch (IOException e) {
			if (Logging.logEnabled) Logging.logMessage("[ModdedWeathering] Could not read " + file + ": " + e);
		}
		return lines;
	}

	private static void writeFile() {
		File file = getFile();
		try {
			File folder = file.getParentFile();
			if (folder != null && !folder.isDirectory()) folder.mkdirs();

			List<Entry> sorted = new ArrayList<>(entries.values());
			sorted.sort(Comparator.comparing((Entry entry) -> entry.mod.toLowerCase())
					.thenComparing(entry -> entry.type)
					.thenComparing(entry -> entry.id));

			try (BufferedWriter writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
				writer.write("# Dynamic Settlements: weathering of objects and floors added by other mods.\n");
				writer.write("# This file is written by the game. Change these in game instead: the server owner can type /dsweathering.\n");
				writer.write("# Tiers: none (never weathers), wood, surface, reinforced, advanced, immune.\n");
				writer.write("# Sources: owner (set in game, never changed automatically), laststation, rules, recipe, name, wall, fence, unknown, notbuilding.\n");
				writer.write("# type\tid\ttier\tsource\tmod\tname\n");
				for (Entry entry : sorted) {
					writer.write(entry.type + "\t" + entry.id + "\t" + tierToText(entry.tier) + "\t" + entry.source
							+ "\t" + clean(entry.mod) + "\t" + clean(getDisplayName(entry.type, entry.id)) + "\n");
				}
				for (String line : uninstalledLines.values()) {
					writer.write(line + "\n");
				}
			}
		} catch (IOException e) {
			if (Logging.logEnabled) Logging.logMessage("[ModdedWeathering] Could not write " + file + ": " + e);
		}
	}

	private static String clean(String text) {
		return text == null ? "" : text.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
	}

	public static String getDisplayName(String type, String id) {
		try {
			if (typeObject.equals(type)) {
				GameObject object = ObjectRegistry.getObject(id);
				return object == null ? id : object.getDisplayName();
			}
			GameTile tile = TileRegistry.getTile(id);
			return tile == null ? id : tile.getDisplayName();
		} catch (RuntimeException e) {
			return id;
		}
	}

	private static final String[] tierTexts = {"wood", "surface", "reinforced", "advanced", "immune"};

	static String tierToText(int tier) {
		return tier >= 0 && tier < tierTexts.length ? tierTexts[tier] : "none";
	}

	static Integer parseTier(String text) {
		if ("none".equals(text)) return tierNone;
		for (int i = 0; i < tierTexts.length; i++) {
			if (tierTexts[i].equals(text)) return i;
		}
		return null;
	}
}
