package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.level.maps.levelData.settlementData.ServerSettlementData;
import net.bytebuddy.asm.Advice;
import opusliews.jobs.CrossLevelHaulingSystem;
import opusliews.multilevelsettlement.SettlementLevelStorageManager;

@DSMethodPatch(target = ServerSettlementData.class, name = "tickJobs", arguments = {})
public class SettlementCrossLevelHaulingTickPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This ServerSettlementData settlement) {
		SettlementLevelStorageManager.tickLevelStorage(settlement);
		CrossLevelHaulingSystem.refresh(settlement);
	}
}
