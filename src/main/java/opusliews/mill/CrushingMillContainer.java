package opusliews.mill;

import java.util.Collection;
import necesse.engine.network.NetworkClient;
import necesse.engine.network.PacketReader;
import necesse.engine.network.server.ServerClient;
import necesse.entity.objectEntity.ObjectEntity;
import necesse.inventory.Inventory;
import necesse.inventory.container.customAction.EmptyCustomAction;
import necesse.inventory.container.object.OEInventoryContainer;
import necesse.inventory.container.settlement.events.SettlementDataEvent;
import necesse.inventory.recipe.Ingredient;
import necesse.inventory.recipe.Recipe;
import necesse.entity.objectEntity.interfaces.OEInventory;
import necesse.level.maps.Level;

/** The vanilla processing container plus an "Upgrade to ..." action for mills. */
public class CrushingMillContainer extends OEInventoryContainer {
	public final CrushingMillTier tier;
	public final CrushingMillTier upgradeTier;
	public final Ingredient[] upgradeCost;
	public final EmptyCustomAction upgradeMillAction;

	public CrushingMillContainer(NetworkClient client, int uniqueSeed, SettlementDataEvent settlement, OEInventory oeInventory, PacketReader reader) {
		super(client, uniqueSeed, settlement, oeInventory, reader);
		ObjectEntity entity = this.objectEntity;
		this.tier = CrushingMillUpgrade.getTier(entity.getLevel().getObject(entity.tileX, entity.tileY));
		this.upgradeTier = tier == null ? null : tier.next();
		this.upgradeCost = upgradeTier == null ? null : upgradeTier.getUpgradeCost();
		this.upgradeMillAction = this.registerAction(new EmptyCustomAction() {
			@Override
			protected void run() {
				runUpgrade();
			}
		});
	}

	private void runUpgrade() {
		if (upgradeTier == null || upgradeCost == null) return;
		Collection<Inventory> inventories = getCraftInventories();
		if (!canCraftRecipe(upgradeCost, inventories, true, null).canCraft()) return;
		Level level = objectEntity.getLevel();
		if (client.isServer()) {
			ServerClient serverClient = client.getServerClient();
			if (!CrushingMillUpgrade.perform(level, objectEntity.tileX, objectEntity.tileY, tier, upgradeTier, serverClient)) {
				close();
				return;
			}
		}
		Recipe.craft(upgradeCost, client.playerMob.getLevel(), client.playerMob, inventories, null);
		close();
	}
}
