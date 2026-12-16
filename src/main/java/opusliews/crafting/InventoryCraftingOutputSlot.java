package opusliews.crafting;

import necesse.engine.network.client.Client;
import necesse.gfx.forms.components.containerSlot.FormContainerSlot;
import necesse.inventory.container.Container;
import necesse.inventory.container.ContainerAction;
import necesse.inventory.container.ContainerActionResult;
import opusliews.network.PacketInventoryCraftOutputAction;

/** The inventory crafting output slot. Its clicks always go to the inventory container, even while a chest is open. */
public class InventoryCraftingOutputSlot extends FormContainerSlot {
	public InventoryCraftingOutputSlot(Client client, Container inventoryContainer, int outputSlot, int x, int y) {
		super(client, inventoryContainer, outputSlot, x, y);
	}

	@Override
	protected void runAction(ContainerAction action, boolean playSound) {
		ContainerActionResult result = getContainer().applyContainerAction(containerSlotIndex, action);
		client.network.sendPacket(new PacketInventoryCraftOutputAction(action, result.value));
		if ((result.value != 0 || result.error != null) && playSound) playTickSound();
	}
}
