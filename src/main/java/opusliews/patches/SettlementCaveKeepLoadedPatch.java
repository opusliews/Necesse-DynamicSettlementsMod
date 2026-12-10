package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.level.maps.levelData.settlementData.ServerSettlementData;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.SettlementMultiLevelSystem;

@DSMethodPatch(target = ServerSettlementData.class, name = "ensureRegionsLoaded", arguments = {boolean.class})
public class SettlementCaveKeepLoadedPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This ServerSettlementData settlement) {
		SettlementMultiLevelSystem.ensureCaveSettlementLoaded(settlement);
	}
}
