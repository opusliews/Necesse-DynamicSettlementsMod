package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.engine.util.GameBlackboard;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.gameTooltips.ListGameTooltips;
import necesse.inventory.InventoryItem;
import necesse.inventory.item.placeableItem.objectItem.ObjectItem;
import net.bytebuddy.asm.Advice;
import opusliews.worldgengating.WorldgenLockedContainerSystem;

@DSMethodPatch(
		target = ObjectItem.class,
		name = "getTooltips",
		arguments = {InventoryItem.class, PlayerMob.class, GameBlackboard.class}
)
public class WorldgenLockedContainerItemTooltipPatch {
	@Advice.OnMethodExit
	public static void onExit(
			@Advice.Argument(0) InventoryItem item,
			@Advice.Return ListGameTooltips result
	) {
		WorldgenLockedContainerSystem.addPackedItemTooltips(item, result);
	}
}
