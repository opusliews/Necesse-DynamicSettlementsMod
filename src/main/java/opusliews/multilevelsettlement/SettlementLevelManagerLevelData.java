package opusliews.multilevelsettlement;

import necesse.engine.save.LoadData;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.save.SaveData;
import necesse.engine.util.LevelIdentifier;
import necesse.inventory.itemFilter.ItemCategoriesFilter;
import necesse.level.maps.Level;
import necesse.level.maps.levelData.settlementData.SettlementWorkstationRecipe;
import necesse.level.maps.levelData.LevelData;
import opusliews.crafting.SavedItemID;
import opusliews.logging.Logging;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

public class SettlementLevelManagerLevelData extends LevelData {
	public static final String managerKey = "opusmultilevelsettlementmanager";
	private final ArrayList<Entry> entries = new ArrayList<>();

	public static SettlementLevelManagerLevelData get(Level surfaceLevel, boolean createNewIfNull) {
		if (surfaceLevel == null) return null;
		LevelData existing = surfaceLevel.getLevelData(managerKey);
		if (existing instanceof SettlementLevelManagerLevelData) return (SettlementLevelManagerLevelData)existing;
		if (existing != null) {
			if (Logging.logEnabled) Logging.logMessage("[LevelManager] Level data key collision level=" + surfaceLevel.getIdentifier() + " class=" + existing.getClass().getName());
			return null;
		}
		if (!createNewIfNull) return null;
		SettlementLevelManagerLevelData data = new SettlementLevelManagerLevelData();
		surfaceLevel.addLevelData(managerKey, data);
		if (Logging.logEnabled) Logging.logMessage("[LevelManager] Created level-aware settlement manager data level=" + surfaceLevel.getIdentifier());
		return data;
	}

	public synchronized void setEntry(int settlementUniqueID, EntryType type, LevelIdentifier levelIdentifier, int tileX, int tileY, boolean present) {
		entries.removeIf(entry -> entry.settlementUniqueID == settlementUniqueID && entry.type == type && entry.levelIdentifier.equals(levelIdentifier) && entry.tileX == tileX && entry.tileY == tileY);
		if (present) entries.add(new Entry(settlementUniqueID, type, levelIdentifier, tileX, tileY, 0, null, null, null));
	}

	public synchronized void setStorageConfig(int settlementUniqueID, LevelIdentifier levelIdentifier, int tileX, int tileY, int priority, ItemCategoriesFilter filter, Map<Integer, Integer> stockTargets) {
		for (int i = 0; i < entries.size(); i++) {
			Entry entry = entries.get(i);
			if (entry.settlementUniqueID == settlementUniqueID && entry.type == EntryType.STORAGE
					&& entry.levelIdentifier.equals(levelIdentifier) && entry.tileX == tileX && entry.tileY == tileY) {
				entries.set(i, new Entry(settlementUniqueID, EntryType.STORAGE, levelIdentifier, tileX, tileY, priority, copyFilter(filter), entry.workstationRecipes, stockTargets));
				return;
			}
		}
	}

	public synchronized void setWorkstationRecipes(int settlementUniqueID, LevelIdentifier levelIdentifier, int tileX, int tileY, List<SettlementWorkstationRecipe> recipes) {
		for (int i = 0; i < entries.size(); i++) {
			Entry entry = entries.get(i);
			if (entry.settlementUniqueID == settlementUniqueID && entry.type == EntryType.WORKSTATION
					&& entry.levelIdentifier.equals(levelIdentifier) && entry.tileX == tileX && entry.tileY == tileY) {
				entries.set(i, new Entry(settlementUniqueID, EntryType.WORKSTATION, levelIdentifier, tileX, tileY, 0, null, copyRecipes(recipes), null));
				return;
			}
		}
	}

	public synchronized List<Entry> getEntries(int settlementUniqueID) {
		ArrayList<Entry> result = new ArrayList<>();
		for (Entry entry : entries) {
			if (entry.settlementUniqueID == settlementUniqueID) result.add(entry);
		}
		return Collections.unmodifiableList(result);
	}

	public synchronized void clearSettlement(int settlementUniqueID) {
		entries.removeIf(entry -> entry.settlementUniqueID == settlementUniqueID);
	}

	@Override
	public synchronized void addSaveData(SaveData save) {
		super.addSaveData(save);
		for (Entry entry : entries) {
			SaveData entrySave = new SaveData("ENTRY");
			entrySave.addInt("settlementUniqueID", entry.settlementUniqueID);
			entrySave.addSafeString("type", entry.type.name());
			entrySave.addSafeString("level", entry.levelIdentifier.stringID);
			entrySave.addInt("tileX", entry.tileX);
			entrySave.addInt("tileY", entry.tileY);
			if (entry.type == EntryType.STORAGE) {
				entrySave.addInt("priority", entry.priority);
				if (entry.filter != null) {
					SaveData filterSave = new SaveData("filter");
					entry.filter.addSaveData(filterSave);
					if (!filterSave.isEmpty()) entrySave.addSaveData(filterSave);
				}
				if (entry.stockTargets != null && !entry.stockTargets.isEmpty()) {
					SaveData stockSave = new SaveData("stockTargets");
					for (Map.Entry<Integer, Integer> stockEntry : entry.stockTargets.entrySet()) {
						if (stockEntry.getKey() == null || stockEntry.getValue() == null || stockEntry.getValue() <= 0) continue;
						SaveData itemSave = new SaveData("item");
						SavedItemID.save(itemSave, "itemID", stockEntry.getKey());
						itemSave.addInt("stock", stockEntry.getValue());
						stockSave.addSaveData(itemSave);
					}
					if (!stockSave.isEmpty()) entrySave.addSaveData(stockSave);
				}
			}
			else if (entry.type == EntryType.WORKSTATION && entry.workstationRecipes != null) {
				SaveData recipesSave = new SaveData("recipes");
				for (SettlementWorkstationRecipe recipe : entry.workstationRecipes) {
					SaveData recipeSave = new SaveData("recipe");
					recipe.addSaveData(recipeSave, true);
					recipesSave.addSaveData(recipeSave);
				}
				entrySave.addSaveData(recipesSave);
			}
			save.addSaveData(entrySave);
		}
	}

	@Override
	public synchronized void applyLoadData(LoadData save) {
		super.applyLoadData(save);
		entries.clear();
		for (LoadData entrySave : save.getLoadDataByName("ENTRY")) {
			int settlementUniqueID = entrySave.getInt("settlementUniqueID", 0, false);
			String typeName = entrySave.getSafeString("type", null, false);
			String levelName = entrySave.getSafeString("level", null, false);
			int tileX = entrySave.getInt("tileX", 0, false);
			int tileY = entrySave.getInt("tileY", 0, false);
			if (settlementUniqueID == 0 || typeName == null || levelName == null) continue;
			try {
				EntryType type = EntryType.valueOf(typeName);
				int priority = entrySave.getInt("priority", 0, false);
				ItemCategoriesFilter filter = null;
				LoadData filterSave = entrySave.getFirstLoadDataByName("filter");
				if (type == EntryType.STORAGE && filterSave != null) {
					filter = new ItemCategoriesFilter(true);
					filter.applyLoadData(filterSave);
				}
				LinkedHashMap<Integer, Integer> stockTargets = null;
				if (type == EntryType.STORAGE) {
					stockTargets = new LinkedHashMap<>();
					LoadData stockSave = entrySave.getFirstLoadDataByName("stockTargets");
					if (stockSave != null) {
						for (LoadData itemSave : stockSave.getLoadDataByName("item")) {
							int itemID = SavedItemID.load(itemSave, "itemID");
							int stock = itemSave.getInt("stock", 0, false);
							if (itemID >= 0 && stock > 0) stockTargets.put(itemID, stock);
						}
					}
				}
				ArrayList<SettlementWorkstationRecipe> workstationRecipes = null;
				if (type == EntryType.WORKSTATION) {
					workstationRecipes = new ArrayList<>();
					LoadData recipesSave = entrySave.getFirstLoadDataByName("recipes");
					if (recipesSave != null) {
						for (LoadData recipeSave : recipesSave.getLoadDataByName("recipe")) {
							try {
								workstationRecipes.add(new SettlementWorkstationRecipe(recipeSave, true));
							}
							catch (Exception recipeError) {
								if (Logging.logEnabled) Logging.logMessage("[LevelManager] Ignored invalid persisted workstation recipe tile=" + tileX + "," + tileY + " error=" + recipeError.getMessage());
							}
						}
					}
				}
				entries.add(new Entry(settlementUniqueID, type, new LevelIdentifier(levelName), tileX, tileY, priority, filter, workstationRecipes, stockTargets));
			} catch (IllegalArgumentException ignored) {
				if (Logging.logEnabled) Logging.logMessage("[LevelManager] Ignored invalid persisted entry type=" + typeName + " level=" + levelName + " tile=" + tileX + "," + tileY);
			}
		}
		if (Logging.logEnabled && !entries.isEmpty()) Logging.logMessage("[LevelManager] Loaded persisted level-aware manager entries count=" + entries.size() + " level=" + level.getIdentifier());
	}

	public enum EntryType {
		STORAGE,
		WORKSTATION
	}

	public static final class Entry {
		public final int settlementUniqueID;
		public final EntryType type;
		public final LevelIdentifier levelIdentifier;
		public final int tileX;
		public final int tileY;
		public final int priority;
		public final ItemCategoriesFilter filter;
		public final ArrayList<SettlementWorkstationRecipe> workstationRecipes;
		public final LinkedHashMap<Integer, Integer> stockTargets;

		public Entry(int settlementUniqueID, EntryType type, LevelIdentifier levelIdentifier, int tileX, int tileY, int priority, ItemCategoriesFilter filter, List<SettlementWorkstationRecipe> workstationRecipes, Map<Integer, Integer> stockTargets) {
			this.settlementUniqueID = settlementUniqueID;
			this.type = type;
			this.levelIdentifier = levelIdentifier;
			this.tileX = tileX;
			this.tileY = tileY;
			this.priority = priority;
			this.filter = copyFilter(filter);
			this.workstationRecipes = copyRecipes(workstationRecipes);
			this.stockTargets = copyStockTargets(stockTargets);
		}
	}

	private static ArrayList<SettlementWorkstationRecipe> copyRecipes(List<SettlementWorkstationRecipe> recipes) {
		if (recipes == null) return null;
		ArrayList<SettlementWorkstationRecipe> result = new ArrayList<>();
		for (SettlementWorkstationRecipe recipe : recipes) {
			if (recipe == null) continue;
			try {
				Packet packet = new Packet();
				recipe.writePacket(new PacketWriter(packet));
				result.add(new SettlementWorkstationRecipe(recipe.uniqueID, new PacketReader(packet)));
			}
			catch (Exception ignored) {
			}
		}
		return result;
	}

	private static LinkedHashMap<Integer, Integer> copyStockTargets(Map<Integer, Integer> stockTargets) {
		LinkedHashMap<Integer, Integer> result = new LinkedHashMap<>();
		if (stockTargets == null) return result;
		for (Map.Entry<Integer, Integer> entry : stockTargets.entrySet()) {
			if (entry.getKey() == null || entry.getValue() == null || entry.getValue() <= 0) continue;
			result.put(entry.getKey(), entry.getValue());
		}
		return result;
	}

	private static ItemCategoriesFilter copyFilter(ItemCategoriesFilter filter) {
		if (filter == null) return null;
		Packet packet = new Packet();
		filter.writePacket(new PacketWriter(packet));
		ItemCategoriesFilter copy = new ItemCategoriesFilter(true);
		copy.readPacket(new PacketReader(packet));
		return copy;
	}
}
