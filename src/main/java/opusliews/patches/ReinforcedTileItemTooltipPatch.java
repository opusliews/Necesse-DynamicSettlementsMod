package opusliews.patches;

import necesse.engine.util.GameBlackboard;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.gameTooltips.ListGameTooltips;
import necesse.inventory.InventoryItem;
import necesse.inventory.item.placeableItem.tileItem.TileItem;
import net.bytebuddy.asm.Advice;
import opusliews.patching.DSMethodPatch;
import opusliews.reinforcement.ReinforcementTooltips;

@DSMethodPatch(
		target = TileItem.class,
		name = "getTooltips",
		arguments = {InventoryItem.class, PlayerMob.class, GameBlackboard.class}
)
public class ReinforcedTileItemTooltipPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.Argument(0) InventoryItem item, @Advice.Return ListGameTooltips result) {
		ReinforcementTooltips.addItemTierTooltip(item, result);
	}
}
