package opusliews.reinforcement;

import java.util.LinkedList;
import necesse.engine.registries.ItemRegistry;
import necesse.entity.mobs.job.EntityJobWorker;
import necesse.inventory.item.Item;
import necesse.level.maps.levelData.settlementData.SettlementStoragePickupSlot;
import necesse.level.maps.levelData.settlementData.storage.SettlementStorageItemIDIndex;

/** Storage helpers that hand out block items with the lowest added tier first. */
public final class ReinforcementStorage {
	private ReinforcementStorage() {
	}

	/**
	 * Same contract as {@link SettlementStorageItemIDIndex#findPickupSlots(String, EntityJobWorker, java.util.function.Predicate, int, int)}
	 * with min = max = amount, but block items are taken from tier +0 first, then +1 and so on.
	 */
	public static LinkedList<SettlementStoragePickupSlot> findPickupSlotsLowestTierFirst(
			SettlementStorageItemIDIndex index,
			String itemStringID,
			EntityJobWorker worker,
			int amount
	) {
		Item item = ItemRegistry.getItem(itemStringID);
		if (item == null || !ReinforcementItemTier.isTierableItem(item)) {
			return index.findPickupSlots(itemStringID, worker, null, amount, amount);
		}

		LinkedList<SettlementStoragePickupSlot> result = new LinkedList<>();
		int remaining = amount;
		for (int tier = 0; tier <= ReinforcementItemTier.maxTier && remaining > 0; tier++) {
			final int wantedTier = tier;
			LinkedList<SettlementStoragePickupSlot> slots = index.findPickupSlots(
					itemStringID, worker, invItem -> ReinforcementItemTier.get(invItem) == wantedTier, 1, remaining);
			if (slots == null) continue;
			for (SettlementStoragePickupSlot slot : slots) {
				remaining -= slot.item.getAmount();
				result.add(slot);
			}
		}

		if (remaining > 0) {
			for (SettlementStoragePickupSlot slot : result) {
				if (!slot.isRemoved()) slot.remove();
			}
			return null;
		}
		return result;
	}
}
