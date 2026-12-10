package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.inventory.container.mob.ShopContainer;
import net.bytebuddy.asm.Advice;
import opusliews.clay.ClayPackageSystem;

@DSMethodPatch(
		target = ShopContainer.class,
		name = "handleWorkItemsAction",
		arguments = {ShopContainer.WorkItemsAction.class}
)
public class ClayPackageRetrieveInventoryPatch {
	@Advice.OnMethodEnter
	public static void onEnter(
			@Advice.This ShopContainer container,
			@Advice.Argument(0) ShopContainer.WorkItemsAction action
	) {
		if (action == ShopContainer.WorkItemsAction.RECEIVE) {
			ClayPackageSystem.unpackAllPackages(container.humanShop.workInventory);
		}
	}
}
