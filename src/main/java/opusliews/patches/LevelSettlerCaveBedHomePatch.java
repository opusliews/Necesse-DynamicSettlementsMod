package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.level.maps.levelData.settlementData.LevelSettler;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.SettlementCaveBedSystem;

@DSMethodPatch(target = LevelSettler.class, name = "updateHome", arguments = {})
public class LevelSettlerCaveBedHomePatch {
	@Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
	public static boolean onEnter(@Advice.This LevelSettler settler) {
		if (settler.getBed() == null) return false;
		SettlementCaveBedSystem.updateAssignedBedHome(settler);
		return true;
	}
}
