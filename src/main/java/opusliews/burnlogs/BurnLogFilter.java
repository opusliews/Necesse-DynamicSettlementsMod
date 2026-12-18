package opusliews.burnlogs;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.registries.GlobalIngredientRegistry;
import necesse.engine.registries.ItemRegistry;
import necesse.engine.save.LoadData;
import necesse.engine.save.SaveData;
import necesse.inventory.InventoryItem;
import necesse.inventory.item.Item;
import necesse.level.maps.levelData.settlementData.storage.SettlementStorageGlobalIngredientIDIndex;
import necesse.level.maps.levelData.settlementData.storage.SettlementStorageItemIDIndex;
import necesse.level.maps.levelData.settlementData.storage.SettlementStorageRecords;
import necesse.level.maps.levelData.settlementData.storage.SettlementStorageRecordsRegionData;

/**
 * Which log types settlers may burn in one charcoal or clay firing zone: any log, or only the selected types. Selecting a type turns "any log" off; an empty selection without "any log" allows nothing.
 */
public final class BurnLogFilter {
	private static final int maxSelected = 256;

	private boolean anyLogs = true;
	private final LinkedHashSet<String> selected = new LinkedHashSet<>();

	public BurnLogFilter() {
	}

	public BurnLogFilter(boolean anyLogs, Collection<String> selected) {
		set(anyLogs, selected);
	}

	public BurnLogFilter copy() {
		return new BurnLogFilter(anyLogs, selected);
	}

	public boolean isAnyLogs() {
		return anyLogs;
	}

	public Set<String> getSelected() {
		return Collections.unmodifiableSet(selected);
	}

	public void set(boolean anyLogs, Collection<String> selected) {
		this.selected.clear();
		if (selected != null) {
			for (String stringID : selected) {
				if (stringID != null && !stringID.isEmpty() && this.selected.size() < maxSelected) this.selected.add(stringID);
			}
		}
		this.anyLogs = anyLogs && this.selected.isEmpty();
	}

	public void set(BurnLogFilter other) {
		set(other.anyLogs, other.selected);
	}

	public boolean isAllowed(Item item) {
		return item != null && item.isGlobalIngredient("anylog") && (anyLogs || selected.contains(item.getStringID()));
	}

	public boolean isAllowed(InventoryItem item) {
		return item != null && isAllowed(item.item);
	}

	/** Logs of the allowed types in the settlement storage. */
	public int countAllowed(SettlementStorageRecords records) {
		if (records == null) return 0;
		if (anyLogs) {
			SettlementStorageRecordsRegionData data = records.getIndex(SettlementStorageGlobalIngredientIDIndex.class)
					.getGlobalIngredient(GlobalIngredientRegistry.getGlobalIngredientID("anylog"));
			return data == null ? 0 : data.getTotalItems();
		}
		SettlementStorageItemIDIndex index = records.getIndex(SettlementStorageItemIDIndex.class);
		int total = 0;
		for (String stringID : selected) {
			Item item = ItemRegistry.getItem(stringID);
			if (isAllowed(item)) total += index.getTotalItems(item);
		}
		return total;
	}

	/** Every log type the pits accept, in registry order. */
	public static List<Item> getLogItems() {
		ArrayList<Item> result = new ArrayList<>();
		for (Object value : ItemRegistry.getItems()) {
			Item item = (Item)value;
			if (item.isGlobalIngredient("anylog")) result.add(item);
		}
		return result;
	}

	public void addSaveData(SaveData save) {
		save.addBoolean("burnAnyLogs", anyLogs);
		if (!selected.isEmpty()) save.addSafeString("burnLogs", String.join(",", selected));
	}

	public void applyLoadData(LoadData save) {
		String logs = save.getSafeString("burnLogs", "", false);
		ArrayList<String> loaded = new ArrayList<>();
		for (String stringID : logs.split(",")) {
			if (!stringID.isEmpty()) loaded.add(stringID);
		}
		set(save.getBoolean("burnAnyLogs", true, false), loaded);
	}

	public void writePacket(PacketWriter writer) {
		writer.putNextBoolean(anyLogs);
		writer.putNextShortUnsigned(selected.size());
		for (String stringID : selected) writer.putNextString(stringID);
	}

	public static BurnLogFilter readPacket(PacketReader reader) {
		boolean any = reader.getNextBoolean();
		int count = Math.min(maxSelected, reader.getNextShortUnsigned());
		ArrayList<String> list = new ArrayList<>();
		for (int i = 0; i < count; i++) list.add(reader.getNextString());
		return new BurnLogFilter(any, list);
	}
}
