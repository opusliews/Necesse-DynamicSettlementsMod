package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.level.maps.levelData.settlementData.LevelSettler;
import necesse.level.maps.levelData.settlementData.ZoneTester;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.SettlementLevelZoneSystem;

@DSMethodPatch(target = LevelSettler.class, name = "isTileInRestrictZoneTester", arguments = {})
public class LevelSettlerIndependentRestrictZoneTesterPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This LevelSettler levelSettler, @Advice.Return(readOnly = false) ZoneTester result) {
		ZoneTester custom = SettlementLevelZoneSystem.getCustomRestrictZoneTester(levelSettler);
		if (custom != null) result = custom;
	}
}
