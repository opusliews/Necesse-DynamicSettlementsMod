package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.level.maps.levelData.settlementData.settler.SettlerMob;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.SettlementResidentSystem;

@DSMethodPatch(target = SettlerMob.class, name = "isSettlerOnCurrentLevel", arguments = {})
public class SettlerMultiLevelCurrentLevelPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This SettlerMob settler, @Advice.Return(readOnly = false) boolean result) {
		if (!result && SettlementResidentSystem.isSettlerInSettlementDomain(settler)) result = true;
	}
}
