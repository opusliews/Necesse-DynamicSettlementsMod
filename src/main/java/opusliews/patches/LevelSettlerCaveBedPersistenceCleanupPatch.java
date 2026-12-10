package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.level.maps.levelData.settlementData.LevelSettler;
import necesse.level.maps.levelData.settlementData.SettlementBed;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.SettlementCaveBedSystem;

@DSMethodPatch(target = LevelSettler.class, name = "assignBed", arguments = {SettlementBed.class})
public class LevelSettlerCaveBedPersistenceCleanupPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This LevelSettler settler) {
		SettlementCaveBedSystem.onNonCaveBedAssigned(settler);
	}
}
