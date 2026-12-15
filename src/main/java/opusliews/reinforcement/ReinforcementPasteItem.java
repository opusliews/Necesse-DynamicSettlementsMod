package opusliews.reinforcement;

import necesse.engine.localization.Localization;
import necesse.engine.util.GameBlackboard;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.gameTooltips.ListGameTooltips;
import necesse.inventory.InventoryItem;
import necesse.inventory.item.matItem.MatItem;

public class ReinforcementPasteItem extends MatItem {
	public final int pasteTier;

	public ReinforcementPasteItem(int pasteTier, Rarity rarity) {
		super(250, rarity);
		this.pasteTier = pasteTier;
	}

	@Override
	public ListGameTooltips getTooltips(InventoryItem item, PlayerMob perspective, GameBlackboard blackboard) {
		ListGameTooltips tooltips = super.getTooltips(item, perspective, blackboard);
		tooltips.add(Localization.translate("itemtooltip", "reinforcementpastetip", "from", pasteTier - 1, "to", pasteTier), 400);
		return tooltips;
	}
}
