package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.inventory.container.Container;
import net.bytebuddy.asm.Advice;
import opusliews.crafting.InventoryCraftingTime;

@DSMethodPatch(target = Container.class, name = "tick", arguments = {})
public class InventoryCraftingTickPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This Container container) {
		InventoryCraftingTime.tick(container);
	}
}
