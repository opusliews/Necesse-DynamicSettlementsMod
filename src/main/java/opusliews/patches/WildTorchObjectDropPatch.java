package opusliews.patches;

import java.util.ArrayList;
import necesse.inventory.InventoryItem;
import necesse.level.gameObject.GameObject;
import necesse.level.gameObject.TorchObject;
import necesse.level.gameObject.WallTorchObject;
import necesse.level.maps.Level;
import net.bytebuddy.asm.Advice;
import opusliews.patching.DSMethodPatch;
import opusliews.torch.WildTorchSystem;

@DSMethodPatch(
		target = GameObject.class,
		name = "getObjectDroppedItems",
		arguments = {Level.class, int.class, int.class, int.class, String.class}
)
public class WildTorchObjectDropPatch {
	@Advice.OnMethodExit
	public static void onExit(
			@Advice.This GameObject object,
			@Advice.Argument(0) Level level,
			@Advice.Argument(1) int objectLayerID,
			@Advice.Argument(2) int tileX,
			@Advice.Argument(3) int tileY,
			@Advice.Return(readOnly = false) ArrayList<InventoryItem> result
	) {
		if (object instanceof TorchObject || object instanceof WallTorchObject) {
			result = WildTorchSystem.replaceWildTorchDrops(level, objectLayerID, tileX, tileY, result);
		}
	}
}
