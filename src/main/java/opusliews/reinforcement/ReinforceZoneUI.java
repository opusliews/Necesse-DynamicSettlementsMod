package opusliews.reinforcement;

import java.awt.Rectangle;
import necesse.engine.localization.message.LocalMessage;
import necesse.gfx.forms.components.FormContentBox;
import necesse.gfx.forms.components.FormFlow;
import necesse.gfx.forms.components.localComponents.FormLocalTextButton;
import necesse.gfx.forms.presets.containerComponent.settlement.SettlementAssignWorkForm;
import necesse.level.maps.levelData.settlementData.zones.SettlementWorkZoneRegistry;
import opusliews.zones.SettlementWorkZoneClientUI;

public final class ReinforceZoneUI {
	private ReinforceZoneUI() {
	}

	public static void addAssignButton(SettlementAssignWorkForm form, FormFlow flow, FormContentBox content) {
		if (form.client.getLevel() == null) return;
		int y = flow.next(40);
		// Same layout as the vanilla zone rows without a settings button: wide button, then the eye.
		int buttonWidth = content.getWidth() - 32 - 32;
		FormLocalTextButton assignButton = content.addComponent(new FormLocalTextButton("ui", "settlementassignreinforce", 16, y, buttonWidth));
		assignButton.onClicked(e -> SettlementWorkZoneClientUI.startTool(form, SettlementWorkZoneRegistry.getZoneID(ReinforceZone.stringID)));
		assignButton.setLocalTooltip(new LocalMessage("ui", "settlementreinforcetip"));
		content.addComponent(form.getHideButton(
				assignButton.getX() + assignButton.getWidth(), y,
				ReinforceZone.hideZones,
				new LocalMessage("ui", "hidebutton"),
				new LocalMessage("ui", "showbutton")));
		int requiredHeight = flow.next() + 8;
		if (requiredHeight > form.work.getHeight()) {
			form.work.setHeight(requiredHeight);
			content.setHeight(requiredHeight);
		}
		content.setContentBox(new Rectangle(0, 0, content.getWidth(), requiredHeight));
	}
}
