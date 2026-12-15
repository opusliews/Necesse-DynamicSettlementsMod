package opusliews.patches;

import necesse.entity.mobs.PlayerMob;
import necesse.inventory.InventoryItem;
import necesse.inventory.item.Item;
import necesse.level.maps.Level;
import net.bytebuddy.asm.Advice;
import opusliews.patching.DSMethodPatch;
import opusliews.reinforcement.ReinforcementItemTier;

/** Block items with different added reinforcement tiers never stack together. */
@DSMethodPatch(
		target = Item.class,
		name = "canCombineItem",
		arguments = {Level.class, PlayerMob.class, InventoryItem.class, InventoryItem.class, String.class}
)
public class ReinforcedItemCombinePatch {
	@Advice.OnMethodExit
	public static void onExit(
			@Advice.Argument(2) InventoryItem me,
			@Advice.Argument(3) InventoryItem them,
			@Advice.Return(readOnly = false) boolean result
	) {
		if (result && them != null && !ReinforcementItemTier.sameTier(me, them)) {
			result = false;
		}
	}
}
