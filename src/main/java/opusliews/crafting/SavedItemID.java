package opusliews.crafting;

import necesse.engine.registries.ItemRegistry;
import necesse.engine.save.LoadData;
import necesse.engine.save.SaveData;
import necesse.inventory.item.Item;

/**
 * Saves items by string ID. Numeric item IDs depend on the registration order, so they can point to another item
 * after the game or any mod is updated, added, removed or reordered.
 */
public final class SavedItemID {
	private SavedItemID() {
	}

	public static void save(SaveData data, String name, int itemID) {
		Item item = ItemRegistry.getItem(itemID);
		if (item != null) data.addSafeString(name + "String", item.getStringID());
	}

	/** @return the current ID of the saved item, or -1 if it no longer exists. Older saves only have the numeric ID. */
	public static int load(LoadData data, String name) {
		String stringID = data.getSafeString(name + "String", null, false);
		if (stringID != null) return ItemRegistry.getItemID(stringID);
		return data.getInt(name, -1, false);
	}

	/** Same as {@link #load(LoadData, String)}, but corrects the numeric ID of older saves with the saved recipe when possible. */
	public static int load(LoadData data, String name, int sourceType, String recipeKey) {
		int itemID = load(data, name);
		if (itemID < 0 || data.getSafeString(name + "String", null, false) != null) return itemID;
		return CraftingTaskLogic.findRecipeItemID(itemID, sourceType, recipeKey);
	}
}
