package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.level.maps.levelData.settlementData.NetworkSettlementData;
import necesse.level.maps.levelData.settlementData.settler.SettlerMob;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.SettlementResidentSystem;

@DSMethodPatch(target = SettlerMob.class, name = "isSettlerWithinSettlement", arguments = {NetworkSettlementData.class})
public class SettlerMultiLevelWithinSettlementPatch {
	@Advice.OnMethodExit
	public static void onExit(
			@Advice.This SettlerMob settler,
			@Advice.Argument(0) NetworkSettlementData settlement,
			@Advice.Return(readOnly = false) boolean result
	) {
		if (!result && SettlementResidentSystem.isSettlerInSettlementDomain(settler, settlement)) result = true;
	}
}
