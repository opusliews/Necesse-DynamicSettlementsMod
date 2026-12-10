package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.engine.network.client.Client;
import necesse.inventory.container.Container;
import net.bytebuddy.asm.Advice;
import opusliews.crafting.InventoryCraftingTime;

@DSMethodPatch(target = Client.class, name = "initInventoryContainer", arguments = {})
public class InventoryCraftingClientContainerPatch {
	@Advice.OnMethodEnter
	public static Container onEnter(@Advice.FieldValue("inventoryContainer") Container inventoryContainer) {
		return inventoryContainer;
	}

	@Advice.OnMethodExit
	public static void onExit(
			@Advice.Enter Container oldContainer,
			@Advice.FieldValue("inventoryContainer") Container newContainer
	) {
		InventoryCraftingTime.onInventoryContainerReplaced(oldContainer, newContainer, "client");
	}
}
