package opusliews.moddedweathering;

import necesse.engine.GlobalData;
import necesse.engine.localization.message.GameMessage;
import necesse.engine.localization.message.LocalMessage;
import necesse.engine.network.client.Client;
import necesse.engine.state.MainGame;
import necesse.engine.window.GameWindow;
import necesse.engine.window.WindowManager;
import necesse.gfx.forms.Form;
import necesse.gfx.forms.components.FormContentBox;
import necesse.gfx.forms.components.FormContentIconButton;
import necesse.gfx.forms.components.FormDropdownSelectionButton;
import necesse.gfx.forms.components.FormInputSize;
import necesse.gfx.forms.components.FormLabel;
import necesse.gfx.forms.components.FormTextInput;
import necesse.gfx.forms.components.localComponents.FormLocalCheckBox;
import necesse.gfx.forms.components.localComponents.FormLocalLabel;
import necesse.gfx.gameFont.FontOptions;
import necesse.gfx.ui.ButtonColor;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The server owner's window for objects and floors from other mods: one row per placeable piece, with
 * a dropdown to keep the automatic tier, make it never weather, or pick a resistance tier.
 */
public class ModdedWeatheringForm extends Form {
	private static final int formWidth = 760;
	private static final int formHeight = 520;
	private static final int rowHeight = 46;
	private static final int dropdownWidth = 300;

	private static ModdedWeatheringForm openForm;

	private final MainGame mainGame;
	private final FormTextInput search;
	private final FormLocalCheckBox showAll;
	private final FormContentBox list;

	private ModdedWeatheringForm(MainGame mainGame) {
		super("dsmoddedweathering", formWidth, formHeight);
		this.mainGame = mainGame;

		addComponent(new FormLocalLabel("ui", "dsmoddedweathertitle", new FontOptions(20), -1, 10, 10, formWidth - 60));
		addComponent(new FormContentIconButton(formWidth - 34, 8, FormInputSize.SIZE_24, ButtonColor.RED,
				getInterfaceStyle().button_cross, new LocalMessage("ui", "closebutton"))).onClicked(event -> close());

		addComponent(new FormLocalLabel("ui", "dsmoddedweatherhelp", new FontOptions(12), -1, 10, 38, formWidth - 20));

		search = addComponent(new FormTextInput(10, 84, FormInputSize.SIZE_24, 300, 60));
		search.placeHolder = new LocalMessage("ui", "dsmoddedweathersearch");
		search.rightClickToClear = true;
		search.onChange(event -> rebuildRows());

		showAll = addComponent(new FormLocalCheckBox("ui", "dsmoddedweathershowall", 325, 88, formWidth - 335));
		showAll.onClicked(event -> rebuildRows());

		list = addComponent(new FormContentBox(0, 116, formWidth, formHeight - 116));
		rebuildRows();
	}

	/** Called on the client whenever the server sends the table. */
	static void onTableUpdated(boolean openWindow) {
		if (!(GlobalData.getCurrentState() instanceof MainGame)) return;
		MainGame mainGame = (MainGame)GlobalData.getCurrentState();

		if (openForm != null) {
			openForm.rebuildRows();
			return;
		}
		if (openWindow) {
			openForm = new ModdedWeatheringForm(mainGame);
			mainGame.formManager.addComponent(openForm);
			openForm.onWindowResized(WindowManager.getWindow());
		}
	}

	private void close() {
		if (openForm == this) openForm = null;
		mainGame.formManager.removeComponent(this);
	}

	@Override
	public void onWindowResized(GameWindow window) {
		super.onWindowResized(window);
		setPosMiddle(window.getHudWidth() / 2, window.getHudHeight() / 2);
	}

	@Override
	public void dispose() {
		if (openForm == this) openForm = null;
		super.dispose();
	}

	private void rebuildRows() {
		int scroll = list.getScrollY();
		list.clearComponents();

		String filter = search.getText() == null ? "" : search.getText().trim().toLowerCase(Locale.ROOT);
		List<Row> rows = new ArrayList<>();
		for (ModdedWeathering.Entry entry : ModdedWeathering.getEntries()) {
			if (!showAll.checked && !entry.isBuildingPiece() && !entry.isOwnerSet()) continue;
			Row row = new Row(entry, ModdedWeathering.getDisplayName(entry.type, entry.id));
			if (!filter.isEmpty() && !row.matches(filter)) continue;
			rows.add(row);
		}
		rows.sort(Comparator.comparing((Row row) -> row.entry.mod.toLowerCase(Locale.ROOT))
				.thenComparing(row -> row.name.toLowerCase(Locale.ROOT)));

		int y = 4;
		if (rows.isEmpty()) {
			list.addComponent(new FormLocalLabel("ui",
					ModdedWeathering.getEntries().isEmpty() ? "dsmoddedweathernomods" : "dsmoddedweathernomatch",
					new FontOptions(16), 0, formWidth / 2, 20, formWidth - 40));
			y = 60;
		}
		for (Row row : rows) {
			addRow(row, y);
			y += rowHeight;
		}

		list.setContentBox(new java.awt.Rectangle(0, 0, formWidth, Math.max(y + 4, list.getHeight())));
		list.setScrollY(scroll);
	}

	private void addRow(Row row, int y) {
		ModdedWeathering.Entry entry = row.entry;
		int textWidth = formWidth - dropdownWidth - 40;

		list.addComponent(new FormLabel(row.name, new FontOptions(16), -1, 12, y + 4, textWidth));
		GameMessage detail = new LocalMessage("ui", "dsmoddedweatherdetail",
				"mod", entry.mod,
				"source", new LocalMessage("ui", "dsmoddedweathersource" + entry.source));
		list.addComponent(new FormLocalLabel(detail, new FontOptions(12).color(new Color(90, 90, 90)), -1, 12, y + 24, textWidth));

		FormDropdownSelectionButton<Integer> dropdown = list.addComponent(new FormDropdownSelectionButton<>(
				formWidth - dropdownWidth - 22, y + 8, FormInputSize.SIZE_24, ButtonColor.BASE, dropdownWidth));
		dropdown.options.add(ModdedWeathering.tierAutomatic, new LocalMessage("ui", "dsmoddedweatherauto", "tier", tierName(entry.autoTier)));
		dropdown.options.add(ModdedWeathering.tierNone, tierName(ModdedWeathering.tierNone));
		for (int tier = 0; tier <= 4; tier++) {
			dropdown.options.add(tier, tierName(tier));
		}

		if (entry.isOwnerSet()) {
			dropdown.setSelected(entry.tier, tierName(entry.tier));
		} else {
			dropdown.setSelected(ModdedWeathering.tierAutomatic, new LocalMessage("ui", "dsmoddedweatherauto", "tier", tierName(entry.autoTier)));
		}

		dropdown.onSelected(event -> {
			Client client = mainGame.getClient();
			if (client != null) client.network.sendPacket(new PacketModdedWeatheringSet(entry.type, entry.id, event.value));
		});
	}

	static GameMessage tierName(int tier) {
		return tier < 0 ? new LocalMessage("ui", "dsmoddedweathernone") : new LocalMessage("ui", "dsmoddedweathertier" + tier);
	}

	private static final class Row {
		final ModdedWeathering.Entry entry;
		final String name;

		Row(ModdedWeathering.Entry entry, String name) {
			this.entry = entry;
			this.name = name == null ? entry.id : name;
		}

		boolean matches(String filter) {
			return name.toLowerCase(Locale.ROOT).contains(filter)
					|| entry.mod.toLowerCase(Locale.ROOT).contains(filter)
					|| entry.id.toLowerCase(Locale.ROOT).contains(filter);
		}
	}
}
