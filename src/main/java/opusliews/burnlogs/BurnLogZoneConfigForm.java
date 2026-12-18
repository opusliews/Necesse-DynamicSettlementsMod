package opusliews.burnlogs;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import necesse.engine.localization.message.LocalMessage;
import necesse.engine.localization.message.StaticMessage;
import necesse.engine.window.GameWindow;
import necesse.engine.window.WindowManager;
import necesse.gfx.forms.ContainerComponent;
import necesse.gfx.forms.Form;
import necesse.gfx.forms.FormSwitcher;
import necesse.gfx.forms.components.FormCheckBox;
import necesse.gfx.forms.components.FormContentBox;
import necesse.gfx.forms.components.FormContentIconButton;
import necesse.gfx.forms.components.FormFlow;
import necesse.gfx.forms.components.FormInputSize;
import necesse.gfx.forms.components.FormItemIcon;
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
import necesse.inventory.InventoryItem;
import necesse.inventory.container.Container;
import necesse.inventory.container.settlement.SettlementContainer;
import necesse.inventory.container.settlement.events.SettlementWorkZoneNameEvent;
import necesse.inventory.item.Item;
import necesse.level.maps.levelData.settlementData.zones.SettlementWorkZone;
import opusliews.network.PacketBurnLogFilterUpdate;

/**
 * Settings of one charcoal or clay firing zone: rename and delete like the basic zone form, "Burn any logs", and
 * "Burn Selected Logs" with a Choose button that opens the list of log types.
 */
public class BurnLogZoneConfigForm extends FormSwitcher implements WorkZoneConfigComponent {
	private static final int listMaxHeight = 360;
	private static final int logRowHeight = 36;

	public final SettlementAssignWorkForm<?> assignWork;
	public final SettlementWorkZone zone;
	private final BurnLogFilterZone filterZone;
	public final Form configForm;
	private final Form chooseForm;
	protected final ConfirmationForm deleteConfirm;
	public final FormLabelEdit label;
	public final FormContentIconButton renameButton;
	public LocalMessage renameTip;
	private final FormCheckBox anyLogsCheckbox;
	private final FormLocalTextButton chooseButton;
	private final LinkedHashMap<String, FormCheckBox> logCheckboxes = new LinkedHashMap<>();

	public <Z extends SettlementWorkZone & BurnLogFilterZone> BurnLogZoneConfigForm(SettlementAssignWorkForm<?> assignWork, Z zone, Runnable backPressed) {
		this.assignWork = assignWork;
		this.zone = zone;
		this.filterZone = zone;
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

		anyLogsCheckbox = configForm.addComponent(flow.nextY(new FormLocalCheckBox("ui", "burnanylogs", 5, 0, true, configForm.getWidth() - 10)));
		anyLogsCheckbox.onClicked(e -> send(new BurnLogFilter(((FormCheckBox)e.from).checked, null)));
		flow.next(8);
		int rowY = flow.next(24);
		configForm.addComponent(new FormLocalLabel("ui", "burnselectedlogs", new FontOptions(16), -1, 5, rowY + 4));
		chooseButton = configForm.addComponent(new FormLocalTextButton(
				"ui", "burnlogschoose", configForm.getWidth() - 5 - 120, rowY, 120, FormInputSize.SIZE_24, ButtonColor.BASE));
		chooseButton.onClicked(e -> openChooseForm());

		flow.next(20);
		configForm.addComponent(flow.nextY(new FormLocalTextButton("ui", "backbutton", 40, 0, configForm.getWidth() - 80, FormInputSize.SIZE_24, ButtonColor.BASE)))
				.onClicked(e -> backPressed.run());
		flow.next(5);
		configForm.setHeight(flow.next());

		chooseForm = addComponent(new Form(380, 200));
		FormFlow chooseFlow = new FormFlow(5);
		chooseForm.addComponent(new FormLocalLabel("ui", "burnlogschoosetitle", new FontOptions(20), 0, chooseForm.getWidth() / 2, chooseFlow.next(30)));
		List<Item> logs = BurnLogFilter.getLogItems();
		int listHeight = Math.min(listMaxHeight, Math.max(logRowHeight, logs.size() * logRowHeight));
		FormContentBox list = chooseForm.addComponent(new FormContentBox(0, chooseFlow.next(listHeight), chooseForm.getWidth(), listHeight));
		int y = 0;
		for (Item log : logs) {
			InventoryItem icon = new InventoryItem(log);
			list.addComponent(new FormItemIcon(10, y, icon, false));
			FormCheckBox checkbox = list.addComponent(new FormLocalCheckBox(
					log.getLocalization(icon), 52, y + 9, false, chooseForm.getWidth() - 80));
			checkbox.onClicked(e -> sendSelection());
			logCheckboxes.put(log.getStringID(), checkbox);
			y += logRowHeight;
		}
		list.setContentBox(new Rectangle(0, 0, chooseForm.getWidth(), Math.max(listHeight, y)));
		chooseFlow.next(10);
		chooseForm.addComponent(chooseFlow.nextY(new FormLocalTextButton("ui", "backbutton", 40, 0, chooseForm.getWidth() - 80, FormInputSize.SIZE_24, ButtonColor.BASE)))
				.onClicked(e -> makeCurrent(configForm));
		chooseFlow.next(5);
		chooseForm.setHeight(chooseFlow.next());

		applyFilter(filterZone.getLogFilter());
		makeCurrent(configForm);
		onWindowResized(WindowManager.getWindow());
	}

	private void openChooseForm() {
		makeCurrent(chooseForm);
	}

	private void applyFilter(BurnLogFilter filter) {
		anyLogsCheckbox.checked = filter.isAnyLogs();
		anyLogsCheckbox.setActive(filter.getSelected().isEmpty());
		chooseButton.setActive(!filter.isAnyLogs());
		for (Map.Entry<String, FormCheckBox> entry : logCheckboxes.entrySet()) {
			entry.getValue().checked = filter.getSelected().contains(entry.getKey());
		}
	}

	private void sendSelection() {
		ArrayList<String> selected = new ArrayList<>();
		for (Map.Entry<String, FormCheckBox> entry : logCheckboxes.entrySet()) {
			if (entry.getValue().checked) selected.add(entry.getKey());
		}
		send(new BurnLogFilter(false, selected));
	}

	private void send(BurnLogFilter filter) {
		filterZone.setLogFilter(filter);
		applyFilter(filter);
		assignWork.client.network.sendPacket(new PacketBurnLogFilterUpdate(zone.getUniqueID(), filter));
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
		if (chooseForm != null) ContainerComponent.setPosInventory(chooseForm);
	}
}
