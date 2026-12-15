package opusliews.patches;

import necesse.engine.network.server.ServerClient;
import necesse.inventory.InventoryItem;
import necesse.inventory.item.placeableItem.objectItem.ObjectItem;
import necesse.level.gameObject.GameObject;
import necesse.level.maps.Level;
import net.bytebuddy.asm.Advice;
import opusliews.patching.DSMethodPatch;
import opusliews.reinforcement.ReinforcementItemTier;

/** Placing a block item that kept an added tier gives the placed block that tier again. */
@DSMethodPatch(
		target = ObjectItem.class,
		name = "onPlaceObject",
		arguments = {GameObject.class, Level.class, int.class, int.class, int.class, int.class, ServerClient.class, InventoryItem.class}
)
public class ReinforcedObjectItemPlacePatch {
	@Advice.OnMethodEnter
	public static void onEnter(@Advice.Argument(7) InventoryItem item) {
		ReinforcementItemTier.setPendingPlacement(item == null ? null : item.item.getStringID(), ReinforcementItemTier.get(item));
	}

	@Advice.OnMethodExit(onThrowable = Throwable.class)
	public static void onExit() {
		ReinforcementItemTier.clearPendingPlacement();
	}
}
