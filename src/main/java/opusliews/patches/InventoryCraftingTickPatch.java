package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.engine.network.server.ServerClient;
import necesse.inventory.container.Container;
import net.bytebuddy.asm.Advice;
import opusliews.crafting.InventoryCraftingTime;

/** The game only ticks the open container, so a hand craft would pause while e.g. a chest is open. */
@DSMethodPatch(target = ServerClient.class, name = "tick", arguments = {})
public class InventoryCraftingTickPatch {
	@Advice.OnMethodExit
	public static void onExit(
			@Advice.This ServerClient client,
			@Advice.FieldValue("inventoryContainer") Container inventoryContainer
	) {
		if (inventoryContainer != null && !client.isDead()) InventoryCraftingTime.tick(inventoryContainer);
	}
}
