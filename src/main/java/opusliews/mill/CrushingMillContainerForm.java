package opusliews.mill;

import java.awt.Rectangle;
import necesse.engine.Settings;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.engine.localization.Localization;
import necesse.engine.localization.message.LocalMessage;
import necesse.engine.network.client.Client;
import necesse.engine.registries.ObjectRegistry;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.GameBackground;
import necesse.gfx.fairType.FairType;
import necesse.gfx.fairType.TypeParsers;
import necesse.gfx.forms.components.FormFairTypeButton;
import necesse.gfx.forms.components.FormInputSize;
import necesse.gfx.forms.presets.containerComponent.object.ProcessingInventoryContainerForm;
import necesse.gfx.gameFont.FontOptions;
import necesse.gfx.gameTooltips.FairTypeTooltip;
import necesse.gfx.gameTooltips.GameTooltipManager;
import necesse.gfx.gameTooltips.ListGameTooltips;
import necesse.gfx.gameTooltips.SpacerGameTooltip;
import necesse.gfx.gameTooltips.TooltipLocation;
import necesse.gfx.ui.ButtonColor;
import necesse.inventory.InventoryItem;
import necesse.inventory.recipe.CanCraft;
import necesse.inventory.recipe.Ingredient;
import necesse.level.gameObject.GameObject;

public class CrushingMillContainerForm extends ProcessingInventoryContainerForm {
	private final CrushingMillContainer millContainer;
	private FormFairTypeButton upgradeButton;
	private CanCraft upgradeCanCraft;

	public CrushingMillContainerForm(Client client, CrushingMillContainer container) {
		super(client, container);
		this.millContainer = container;
		if (container.upgradeTier == null) return;

		final GameObject upgradeObject = ObjectRegistry.getObject(container.upgradeTier.objectStringID);
		if (upgradeObject == null || upgradeObject.getObjectItem() == null) return;
		final InventoryItem upgradeItem = new InventoryItem(upgradeObject.getObjectItem());
		int buttonWidth = 220;
		int y = this.inventoryForm.getHeight();
		LocalMessage upgradeMessage = new LocalMessage("ui", "upgradeto", "upgrade", TypeParsers.getItemParseString(upgradeItem));
		this.upgradeButton = this.inventoryForm.addComponent(new FormFairTypeButton(
				upgradeMessage, this.inventoryForm.getWidth() / 2 - buttonWidth / 2, y, buttonWidth, FormInputSize.SIZE_24, ButtonColor.GREEN) {
			@Override
			protected void addTooltips(PlayerMob perspective) {
				super.addTooltips(perspective);
				ListGameTooltips tooltips = new ListGameTooltips();
				FairType upgradeToType = new FairType();
				FontOptions fontOptions = new FontOptions(Settings.tooltipTextSize).outline();
				upgradeToType.append(fontOptions, Localization.translate("ui", "upgradeto", "upgrade", upgradeObject.getDisplayName()));
				tooltips.add(new FairTypeTooltip(upgradeToType));
				tooltips.add(new SpacerGameTooltip(10));
				tooltips.add(Localization.translate("misc", "recipecostsing"));
				for (int i = 0; i < millContainer.upgradeCost.length; i++) {
					Ingredient ingredient = millContainer.upgradeCost[i];
					tooltips.add(ingredient.getTooltips(
							upgradeCanCraft == null ? ingredient.getIngredientAmount() : upgradeCanCraft.haveIngredients[i],
							upgradeCanCraft != null && upgradeCanCraft.countAllIngredients, null));
				}
				tooltips.add(new SpacerGameTooltip(10));
				tooltips.add(Localization.translate("ui", "dsmillupgradetip" + (container.upgradeTier == CrushingMillTier.PEARLESCENT ? "pearl" : "")));
				GameTooltipManager.addTooltip(tooltips, GameBackground.getItemTooltipBackground(), TooltipLocation.FORM_FOCUS);
			}
		});
		this.upgradeButton.setParsers(TypeParsers.ItemIcon(12));
		this.upgradeButton.onClicked(e -> millContainer.upgradeMillAction.runAndSend());
		this.inventoryForm.setHeight(y + 24 + 6);
	}

	@Override
	public void draw(TickManager tickManager, PlayerMob perspective, Rectangle renderBox) {
		if (upgradeButton != null) {
			upgradeCanCraft = millContainer.canCraftRecipe(millContainer.upgradeCost, millContainer.getCraftInventories(), true, null);
			upgradeButton.setActive(upgradeCanCraft.canCraft());
		}
		super.draw(tickManager, perspective, renderBox);
	}
}
