package opusliews.patches;

import necesse.engine.localization.message.GameMessage;
import necesse.engine.localization.message.LocalMessage;
import necesse.inventory.InventoryItem;
import necesse.inventory.item.Item;
import net.bytebuddy.asm.Advice;
import opusliews.patching.DSMethodPatch;
import opusliews.reinforcement.ReinforcementItemTier;

/** "Stone Wall (+2)" for block items that kept an added reinforcement tier. */
@DSMethodPatch(target = Item.class, name = "getLocalization", arguments = {InventoryItem.class})
public class ReinforcedItemNamePatch {
	@Advice.OnMethodExit
	public static void onExit(
			@Advice.Argument(0) InventoryItem item,
			@Advice.Return(readOnly = false) GameMessage result
	) {
		int tier = ReinforcementItemTier.get(item);
		if (tier > 0 && result != null) {
			result = new LocalMessage("item", "dsreinforcedname", "name", result, "tier", tier);
		}
	}
}
