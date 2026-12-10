package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.objectEntity.FueledIncineratorObjectEntity;
import necesse.inventory.InventoryItem;
import net.bytebuddy.asm.Advice;
import opusliews.earlygame.CharcoalFuelSystem;

@DSMethodPatch(
		target = FueledIncineratorObjectEntity.class,
		name = "isValidFuelItem",
		arguments = {InventoryItem.class}
)
public class IncineratorCharcoalFuelValidationPatch {
	@Advice.OnMethodExit
	public static void onExit(
			@Advice.Argument(0) InventoryItem item,
			@Advice.Return(readOnly = false) boolean result
	) {
		result = CharcoalFuelSystem.isCharcoal(item);
	}
}
