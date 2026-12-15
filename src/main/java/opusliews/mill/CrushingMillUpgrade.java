package opusliews.mill;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import necesse.engine.network.packet.PacketPlaceObject;
import necesse.engine.network.server.ServerClient;
import necesse.engine.registries.ObjectRegistry;
import necesse.entity.levelEvent.SmokePuffCloudLevelEvent;
import necesse.entity.objectEntity.ObjectEntity;
import necesse.entity.objectEntity.ProcessingInventoryObjectEntity;
import necesse.inventory.InventoryItem;
import necesse.inventory.recipe.Ingredient;
import necesse.level.gameObject.GameObject;
import necesse.level.gameObject.container.GrainMillBaseObject;
import necesse.level.maps.Level;
import necesse.level.maps.LevelObject;
import necesse.level.maps.multiTile.MultiTile;
import opusliews.logging.Logging;

public final class CrushingMillUpgrade {
	private CrushingMillUpgrade() {
	}

	public static CrushingMillTier getTier(GameObject object) {
		if (object instanceof CrushingMillObjects.Master) return ((CrushingMillObjects.Master)object).tier;
		if (object != null && object.getStringID().equals("grainmill")) return CrushingMillTier.GRAIN;
		return null;
	}

	public static boolean isMillMaster(GameObject object) {
		return object instanceof GrainMillBaseObject && object.isMultiTileMaster() && getTier(object) != null;
	}

	/**
	 * Replaces the mill at (tileX, tileY) with the next tier, keeping its rotation and the items
	 * that were being processed. The caller has already taken the upgrade cost.
	 */
	public static boolean perform(Level level, int tileX, int tileY, CrushingMillTier from, CrushingMillTier to, ServerClient client) {
		GameObject current = level.getObject(tileX, tileY);
		if (getTier(current) != from || !current.isMultiTileMaster()) return false;
		GameObject upgradeObject = ObjectRegistry.getObject(to.objectStringID);
		if (upgradeObject == null) return false;

		byte rotation = level.getObjectRotation(tileX, tileY);
		ArrayList<InventoryItem> keptItems = new ArrayList<>();
		ObjectEntity oldEntity = level.entityManager.getObjectEntity(tileX, tileY);
		if (oldEntity instanceof ProcessingInventoryObjectEntity) {
			ProcessingInventoryObjectEntity processing = (ProcessingInventoryObjectEntity)oldEntity;
			for (int slot = 0; slot < processing.inventory.getSize(); slot++) {
				InventoryItem item = processing.inventory.getItem(slot);
				keptItems.add(item == null ? null : item.copy());
				processing.inventory.setItem(slot, null);
			}
		}

		MultiTile multiTile = current.getMultiTile(level, 0, tileX, tileY);
		List<LevelObject> lastObjects = new ArrayList<>();
		multiTile.streamObjects(tileX, tileY)
				.filter(e -> level.getObjectID(e.tileX, e.tileY) == ((GameObject)e.value).getID())
				.forEach(e -> lastObjects.add(level.getLevelObject(e.tileX, e.tileY)));
		for (LevelObject lastObject : lastObjects) {
			level.setObject(lastObject.tileX, lastObject.tileY, 0);
		}
		if (oldEntity != null && !oldEntity.removed()) oldEntity.remove();

		upgradeObject.placeObject(level, 0, tileX, tileY, rotation, true);
		level.getServer().network.sendToClientsWithTile(
				new PacketPlaceObject(level, null, 0, tileX, tileY, upgradeObject.getID(), rotation, true, false),
				level, tileX, tileY);
		Rectangle levelRectangle = upgradeObject.getMultiTile(rotation).getLevelRectangle(tileX, tileY);
		level.entityManager.events.add(new SmokePuffCloudLevelEvent(levelRectangle, upgradeObject.mapColor));
		for (LevelObject lastObject : lastObjects) {
			level.sendObjectUpdatePacket(lastObject.tileX, lastObject.tileY);
		}

		ObjectEntity newEntity = level.entityManager.getObjectEntity(tileX, tileY);
		if (newEntity instanceof ProcessingInventoryObjectEntity) {
			ProcessingInventoryObjectEntity processing = (ProcessingInventoryObjectEntity)newEntity;
			for (int slot = 0; slot < keptItems.size() && slot < processing.inventory.getSize(); slot++) {
				if (keptItems.get(slot) != null) processing.inventory.setItem(slot, keptItems.get(slot));
			}
		} else {
			for (InventoryItem item : keptItems) {
				if (item != null) level.entityManager.pickups.add(item.getPickupEntity(level, tileX * 32 + 16, tileY * 32 + 16));
			}
		}

		for (Ingredient refund : from.getUpgradeRefund(to)) {
			InventoryItem refundItem = new InventoryItem(refund.ingredientStringID, refund.getIngredientAmount());
			if (client != null) {
				client.playerMob.getInv().addItemsDropRemaining(refundItem, "addback", client.playerMob, true, true);
			} else {
				level.entityManager.pickups.add(refundItem.getPickupEntity(level, tileX * 32 + 16, tileY * 32 + 16));
			}
		}

		Logging.logMessage("[CrushingMill] Upgraded " + from.objectStringID + " to " + to.objectStringID + " at " + tileX + ", " + tileY);
		return true;
	}
}
