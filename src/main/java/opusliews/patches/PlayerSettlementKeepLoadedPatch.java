package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.level.maps.levelData.settlementData.ServerSettlementData;
import net.bytebuddy.asm.Advice;

@DSMethodPatch(target = ServerSettlementData.class, name = "ensureRegionsLoaded", arguments = {boolean.class})
public class PlayerSettlementKeepLoadedPatch {
	@Advice.OnMethodEnter
	public static void onEnter(
			@Advice.This ServerSettlementData settlement,
			@Advice.Argument(value = 0, readOnly = false) boolean forceLoad
	) {
		if (settlement.networkData.hasOwner()) {
			forceLoad = true;
		}
	}
}
