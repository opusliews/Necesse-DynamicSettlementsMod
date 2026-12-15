package opusliews.patches;

import necesse.engine.network.server.ServerClient;
import necesse.inventory.InventoryItem;
import necesse.inventory.item.placeableItem.tileItem.TileItem;
import necesse.level.gameTile.GameTile;
import necesse.level.maps.Level;
import net.bytebuddy.asm.Advice;
import opusliews.patching.DSMethodPatch;
import opusliews.reinforcement.ReinforcementItemTier;

@DSMethodPatch(
		target = TileItem.class,
		name = "onPlaceTile",
		arguments = {GameTile.class, Level.class, int.class, int.class, ServerClient.class, InventoryItem.class}
)
public class ReinforcedTileItemPlacePatch {
	@Advice.OnMethodEnter
	public static void onEnter(@Advice.Argument(5) InventoryItem item) {
		ReinforcementItemTier.setPendingPlacement(item == null ? null : item.item.getStringID(), ReinforcementItemTier.get(item));
	}

	@Advice.OnMethodExit(onThrowable = Throwable.class)
	public static void onExit() {
		ReinforcementItemTier.clearPendingPlacement();
	}
}
