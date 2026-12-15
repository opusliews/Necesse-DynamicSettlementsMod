package opusliews.reinforcement;

import necesse.inventory.InventoryItem;
import necesse.inventory.item.Item;
import necesse.inventory.item.placeableItem.objectItem.ObjectItem;
import necesse.inventory.item.placeableItem.tileItem.TileItem;

/**
 * Added weathering tiers travel with block items: a reinforced block that is broken drops its item
 * tagged with the tier it had gained from reinforcement paste, and placing that item puts the tier back.
 */
public final class ReinforcementItemTier {
	public static final String gndKey = "dsAddedTier";
	public static final int maxTier = 4;

	private static final ThreadLocal<PendingPlacement> pendingPlacement = new ThreadLocal<>();
	// A pending tier is only meant for the placement that immediately follows it on the same tick.
	private static final long pendingLifetimeNanos = 250_000_000L;

	private ReinforcementItemTier() {
	}

	public static boolean isTierableItem(Item item) {
		return item instanceof ObjectItem || item instanceof TileItem;
	}

	public static int get(InventoryItem item) {
		if (item == null || item.item == null || !isTierableItem(item.item)) return 0;
		return clamp(item.getGndData().getInt(gndKey, 0));
	}

	public static void set(InventoryItem item, int tier) {
		if (item == null || item.item == null || !isTierableItem(item.item)) return;
		tier = clamp(tier);
		if (tier <= 0 && !item.getGndData().hasKey(gndKey)) return;
		item.getGndData().setInt(gndKey, tier);
	}

	public static boolean sameTier(InventoryItem a, InventoryItem b) {
		return get(a) == get(b);
	}

	public static int clamp(int tier) {
		return Math.max(0, Math.min(maxTier, tier));
	}

	/**
	 * Remembers the tier of the item that is about to be placed. The weathering level data picks it
	 * up when the object or tile placement event for the same item fires on this thread.
	 */
	public static void setPendingPlacement(String itemStringID, int tier) {
		if (itemStringID == null || tier <= 0) {
			pendingPlacement.remove();
			return;
		}
		pendingPlacement.set(new PendingPlacement(itemStringID, clamp(tier)));
	}

	public static void clearPendingPlacement() {
		pendingPlacement.remove();
	}

	/** Returns the pending tier for any of the given item string IDs and clears it, or 0. */
	public static int takePendingPlacement(String... candidateItemStringIDs) {
		PendingPlacement pending = pendingPlacement.get();
		if (pending == null) return 0;
		if (System.nanoTime() - pending.createdNanos > pendingLifetimeNanos) {
			pendingPlacement.remove();
			return 0;
		}
		for (String candidate : candidateItemStringIDs) {
			if (candidate != null && candidate.equals(pending.itemStringID)) {
				pendingPlacement.remove();
				return pending.tier;
			}
		}
		return 0;
	}

	private static final class PendingPlacement {
		private final String itemStringID;
		private final int tier;
		private final long createdNanos = System.nanoTime();

		private PendingPlacement(String itemStringID, int tier) {
			this.itemStringID = itemStringID;
			this.tier = tier;
		}
	}

	/**
	 * Called from inlined patch advice: recipes consume block items with the lowest added tier first.
	 * Kept here because advice code cannot contain lambdas.
	 */
	public static void sortLowestTierFirst(necesse.inventory.Inventory inventory, java.util.List<necesse.inventory.SlotPriority> list, String purpose) {
		if (list == null || list.size() < 2 || !"crafting".equals(purpose)) return;
		boolean anyTier = false;
		for (necesse.inventory.SlotPriority priority : list) {
			if (get(inventory.getItem(priority.slot)) > 0) {
				anyTier = true;
				break;
			}
		}
		if (!anyTier) return;
		list.sort((a, b) -> Integer.compare(get(inventory.getItem(a.slot)), get(inventory.getItem(b.slot))));
	}
}
