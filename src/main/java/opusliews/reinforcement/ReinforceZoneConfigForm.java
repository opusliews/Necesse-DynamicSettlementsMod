package opusliews.reinforcement;

import necesse.engine.localization.message.LocalMessage;
import necesse.engine.localization.message.StaticMessage;
import necesse.engine.window.GameWindow;
import necesse.engine.window.WindowManager;
import necesse.gfx.forms.ContainerComponent;
import necesse.gfx.forms.Form;
import necesse.gfx.forms.FormSwitcher;
import necesse.gfx.forms.components.FormCheckBox;
import necesse.gfx.forms.components.FormContentIconButton;
import necesse.gfx.forms.components.FormFlow;
import necesse.gfx.forms.components.FormInputSize;
import necesse.gfx.forms.components.FormLabelEdit;
import necesse.gfx.forms.components.localComponents.FormLocalCheckBox;
import necesse.gfx.forms.components.localComponents.FormLocalLabel;
import necesse.gfx.forms.components.localComponents.FormLocalTextButton;
import necesse.gfx.forms.presets.ConfirmationForm;
import necesse.gfx.forms.presets.containerComponent.object.OEInventoryContainerForm;
import necesse.gfx.forms.presets.containerComponent.settlement.SettlementAssignWorkForm;
import necesse.gfx.forms.presets.containerComponent.settlement.WorkZoneConfigComponent;
import necesse.gfx.gameFont.FontOptions;
import necesse.gfx.ui.ButtonColor;
import necesse.inventory.container.Container;
import necesse.inventory.container.settlement.SettlementContainer;
import necesse.inventory.container.settlement.events.SettlementWorkZoneNameEvent;
import opusliews.network.PacketReinforceZoneSetting;

/** Rename/delete like the basic zone form, plus the "Reinforce Continuously" tick box. */
public class ReinforceZoneConfigForm extends FormSwitcher implements WorkZoneConfigComponent {
	public final SettlementAssignWorkForm<?> assignWork;
	public final ReinforceZone zone;
	public final Form configForm;
	protected final ConfirmationForm deleteConfirm;
	public final FormLabelEdit label;
	public final FormContentIconButton renameButton;
	public LocalMessage renameTip;
	public final FormCheckBox continuousCheckbox;

	public ReinforceZoneConfigForm(SettlementAssignWorkForm<?> assignWork, ReinforceZone zone, Runnable backPressed) {
		this.assignWork = assignWork;
		this.zone = zone;
		this.deleteConfirm = addComponent(new ConfirmationForm("delete", 300, 200));
		this.configForm = addComponent(new Form(400, 200));
		FormFlow flow = new FormFlow(5);
		FontOptions labelOptions = new FontOptions(20);
		this.label = configForm.addComponent(flow.nextY(new FormLabelEdit("", labelOptions, getInterfaceStyle().activeTextColor, 5, 5, 10, 50)), -1000);
		label.onMouseChangedTyping(e -> runLabelUpdate());
		label.onSubmit(e -> runLabelUpdate());
		label.allowItemAppend = true;
		label.setParsers(OEInventoryContainerForm.getParsers(labelOptions));
		label.setText(zone.getName().translate());
		FormFlow iconFlow = new FormFlow(configForm.getWidth() - 4);
		configForm.addComponent(new FormContentIconButton(iconFlow.next(-26) - 24, 4, FormInputSize.SIZE_24, ButtonColor.RED,
				getInterfaceStyle().container_storage_remove, new LocalMessage("ui", "settlementdeletezone"))).onClicked(e -> {
			deleteConfirm.setupConfirmation(new LocalMessage("ui", "settlementareadeleteconfirm", "zone", zone.getName().translate()), () -> {
				((SettlementContainer)assignWork.container).deleteWorkZone.runAndSend(zone.getUniqueID());
				backPressed.run();
			}, () -> makeCurrent(configForm));
			makeCurrent(deleteConfirm);
		});
		this.renameTip = new LocalMessage("ui", "renamebutton");
		this.renameButton = configForm.addComponent(new FormContentIconButton(iconFlow.next(-26) - 24, 4, FormInputSize.SIZE_24, ButtonColor.BASE,
				getInterfaceStyle().container_rename, renameTip));
		renameButton.onClicked(e -> {
			label.setTyping(!label.isTyping());
			runLabelUpdate();
		});
		label.setWidth(iconFlow.next() - 8);
		configForm.addComponent(flow.nextY(new FormLocalLabel(zone.getAbstractName(), new FontOptions(12), -1, 5, 0, configForm.getWidth() - 10)));
		flow.next(10);
		this.continuousCheckbox = configForm.addComponent(flow.nextY(new FormLocalCheckBox("ui", "reinforcezonecontinuous", 5, 0, zone.isContinuous(), configForm.getWidth() - 10)));
		continuousCheckbox.onClicked(e -> {
			boolean checked = ((FormCheckBox)e.from).checked;
			zone.setContinuous(checked);
			assignWork.client.network.sendPacket(new PacketReinforceZoneSetting(zone.getUniqueID(), checked));
		});
		flow.next(4);
		configForm.addComponent(flow.nextY(new FormLocalLabel("ui", "reinforcezonecontinuoustip", new FontOptions(12), -1, 5, 0, configForm.getWidth() - 10)));
		flow.next(20);
		configForm.addComponent(flow.nextY(new FormLocalTextButton("ui", "backbutton", 40, 0, configForm.getWidth() - 80, FormInputSize.SIZE_24, ButtonColor.BASE)))
				.onClicked(e -> backPressed.run());
		flow.next(5);
		configForm.setHeight(flow.next());
		makeCurrent(configForm);
		onWindowResized(WindowManager.getWindow());
	}

	@Override
	protected void init() {
		super.init();
		((Container)assignWork.container).onEvent(SettlementWorkZoneNameEvent.class, event -> {
			if (event.zoneUniqueID != zone.getUniqueID()) return;
			if (!label.isTyping()) {
				zone.setName(event.name);
				label.setText(zone.getName().translate());
			}
		});
	}

	public void runLabelUpdate() {
		if (label.isTyping()) {
			renameButton.setIcon(getInterfaceStyle().container_rename_save);
			renameTip = new LocalMessage("ui", "savebutton");
		} else {
			if (!label.getText().equals(zone.getName().translate())) {
				zone.setName(new StaticMessage(label.getText()));
				((SettlementContainer)assignWork.container).renameWorkZone.runAndSend(zone.getUniqueID(), zone.getName());
			}
			renameButton.setIcon(getInterfaceStyle().container_rename);
			renameTip = new LocalMessage("ui", "renamebutton");
			label.setText(zone.getName().translate());
		}
		renameButton.setTooltips(renameTip);
	}

	@Override
	public void onWindowResized(GameWindow window) {
		super.onWindowResized(window);
		ContainerComponent.setPosInventory(configForm);
	}
}
