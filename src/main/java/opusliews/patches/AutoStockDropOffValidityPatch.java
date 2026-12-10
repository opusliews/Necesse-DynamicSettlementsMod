package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.job.activeJob.DropOffSettlementStorageActiveJob;
import net.bytebuddy.asm.Advice;
import opusliews.crafting.CraftingAutoStockSystem;

@DSMethodPatch(
		target = DropOffSettlementStorageActiveJob.class,
		name = "isValid",
		arguments = {boolean.class}
)
public class AutoStockDropOffValidityPatch {
	@Advice.OnMethodExit
	public static void onExit(
			@Advice.This DropOffSettlementStorageActiveJob job,
			@Advice.Return(readOnly = false) boolean result
	) {
		if (CraftingAutoStockSystem.isTrackedDropOff(job)) {
			result = CraftingAutoStockSystem.isTrackedDropOffValid(job);
		}
	}
}
