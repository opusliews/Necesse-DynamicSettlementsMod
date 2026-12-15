package opusliews.patches;

import java.lang.reflect.Field;

import opusliews.patching.DSMethodPatch;
import necesse.engine.network.client.Client;
import necesse.engine.util.LevelIdentifier;
import necesse.gfx.forms.Form;
import necesse.gfx.forms.components.FormButton;
import necesse.gfx.forms.events.FormEventsHandler;
import necesse.gfx.forms.presets.containerComponent.settlement.SettlementObjectStatusFormManager;
import necesse.inventory.container.settlement.SettlementContainerObjectStatusManager;
import necesse.inventory.container.settlement.SettlementDependantContainer;
import net.bytebuddy.asm.Advice;
import opusliews.logging.Logging;
import opusliews.network.PacketOpenSettlementWorkstation;

/** Uses the level-aware workstation packet for the workstation button on linked cave object forms. */
@DSMethodPatch(target = SettlementObjectStatusFormManager.class, name = "addWorkstationConfigButton", arguments = {Form.class, int.class, int.class})
public class SettlementObjectStatusWorkstationButtonMultiLevelPatch {
	private static final Field clickedEventsField;

	static {
		try {
			clickedEventsField = FormButton.class.getDeclaredField("clickedEvents");
			clickedEventsField.setAccessible(true);
		}
		catch (ReflectiveOperationException e) {
			throw new RuntimeException(e);
		}
	}

	@Advice.OnMethodExit
	public static void onExit(
			@Advice.This SettlementObjectStatusFormManager formManager,
			@Advice.Return boolean added,
			@Advice.FieldValue("container") SettlementDependantContainer container,
			@Advice.FieldValue("manager") SettlementContainerObjectStatusManager manager,
			@Advice.FieldValue("client") Client client) {
		replaceLinkedLevelWorkstationButton(formManager, added, container, manager, client);
	}

	// Advice is inlined into SettlementObjectStatusFormManager. Keep all reflective state
	// access inside this public helper so the transformed vanilla class never directly
	// touches private fields on the patch class.
	public static void replaceLinkedLevelWorkstationButton(
			SettlementObjectStatusFormManager formManager,
			boolean added,
			SettlementDependantContainer container,
			SettlementContainerObjectStatusManager manager,
			Client client) {
		if (!added || formManager == null || container == null || manager == null || client == null || client.getLevel() == null) return;
		if (formManager.configureWorkstationButton == null || container.getSettlementUniqueID() == 0) return;
		if (client.getLevel().getIdentifier().equals(LevelIdentifier.SURFACE_IDENTIFIER)) return;

		try {
			FormEventsHandler handlers = (FormEventsHandler)clickedEventsField.get(formManager.configureWorkstationButton);
			handlers.clearListeners();
			formManager.configureWorkstationButton.onClicked(event -> {
				formManager.openWorkstationConfig = true;
				client.network.sendPacket(new PacketOpenSettlementWorkstation(
						client.getLevel().getIdentifierHashCode(),
						manager.masterTileX,
						manager.masterTileY,
						container.getSettlementUniqueID()
				));
				event.preventDefault();
			});
			if (Logging.logEnabled) Logging.logMessage("[MultiLevelWorkstation] Replaced linked-level object workstation button level=" + client.getLevel().getIdentifier() + " tile=" + manager.masterTileX + "," + manager.masterTileY);
		}
		catch (IllegalAccessException e) {
			if (Logging.logEnabled) Logging.logMessage("[MultiLevelWorkstation] Failed to replace linked-level object workstation button error=" + e.getMessage());
		}
	}
}
