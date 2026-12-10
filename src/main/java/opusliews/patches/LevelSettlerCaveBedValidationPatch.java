package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.level.maps.levelData.settlementData.LevelSettler;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.SettlementCaveBedSystem;

@DSMethodPatch(target = LevelSettler.class, name = "serverTick", arguments = {})
public class LevelSettlerCaveBedValidationPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This LevelSettler settler) {
		SettlementCaveBedSystem.validateAssignedCaveBed(settler);
	}
}
