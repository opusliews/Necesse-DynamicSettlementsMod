package opusliews.torch;

import java.util.ArrayList;
import necesse.inventory.InventoryItem;
import necesse.level.maps.Level;
import opusliews.object.CrudeTorchObject;

/**
 * Keeps real torches something the player has to craft: loot tables give crude torches instead,
 * and torches generated with the world drop a fresh crude torch when broken.
 */
public final class WildTorchSystem {
	public static final String torchStringID = "torch";

	private WildTorchSystem() {
	}

	/**
	 * Objects drop themselves through a LootItem too, always with the loot multiplier prevented.
	 * Those are not loot, and are handled by {@link #replaceWildTorchDrops} instead.
	 */
	public static boolean isTorchLoot(String itemStringID, boolean preventLootMultiplier) {
		return !preventLootMultiplier && torchStringID.equals(itemStringID);
	}

	public static InventoryItem toCrudeTorch(InventoryItem torch) {
		return torch == null ? null : new InventoryItem(CrudeTorchObject.stringID, torch.getAmount());
	}

	/** Torches placed by players or settlers are flagged as player placed, and still drop themselves. */
	public static ArrayList<InventoryItem> replaceWildTorchDrops(
			Level level, int layerID, int tileX, int tileY, ArrayList<InventoryItem> drops
	) {
		if (drops == null || level.objectLayer.isPlayerPlaced(layerID, tileX, tileY)) return drops;

		for (int i = 0; i < drops.size(); i++) {
			InventoryItem drop = drops.get(i);
			if (drop != null && drop.item != null && torchStringID.equals(drop.item.getStringID())) {
				drops.set(i, toCrudeTorch(drop));
			}
		}
		return drops;
	}
}
