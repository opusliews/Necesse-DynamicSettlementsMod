package opusliews.patches;

import necesse.inventory.InventoryItem;
import necesse.inventory.item.Item;
import necesse.level.maps.Level;
import net.bytebuddy.asm.Advice;
import opusliews.patching.DSMethodPatch;
import opusliews.reinforcement.ReinforcementItemTier;

@DSMethodPatch(
		target = Item.class,
		name = "isSameGNDData",
		arguments = {Level.class, InventoryItem.class, InventoryItem.class, String.class}
)
public class ReinforcedItemSameGNDPatch {
	@Advice.OnMethodExit
	public static void onExit(
			@Advice.Argument(1) InventoryItem me,
			@Advice.Argument(2) InventoryItem them,
			@Advice.Return(readOnly = false) boolean result
	) {
		if (result && them != null && !ReinforcementItemTier.sameTier(me, them)) {
			result = false;
		}
	}
}
