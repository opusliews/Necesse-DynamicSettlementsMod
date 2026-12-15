package opusliews.reinforcement;

import necesse.engine.localization.message.LocalMessage;
import necesse.gfx.gameTooltips.ListGameTooltips;
import necesse.inventory.InventoryItem;

public final class ReinforcementTooltips {
	private ReinforcementTooltips() {
	}

	public static void addItemTierTooltip(InventoryItem item, ListGameTooltips tooltips) {
		if (tooltips == null) return;
		int tier = ReinforcementItemTier.get(item);
		if (tier <= 0) return;
		tooltips.add(new LocalMessage("itemtooltip", "dsreinforceditemtip", "tier", tier).translate());
	}
}
