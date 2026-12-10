package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.level.maps.levelData.settlementData.ServerSettlementData;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.SettlementMultiLevelSystem;

@DSMethodPatch(target = ServerSettlementData.class, name = "onDisbanded", arguments = {})
public class SettlementMultiLevelDisbandPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This ServerSettlementData settlement) {
		SettlementMultiLevelSystem.remove(settlement);
	}
}
