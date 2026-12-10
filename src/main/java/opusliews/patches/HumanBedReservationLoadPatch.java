package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.engine.save.LoadData;
import necesse.entity.mobs.friendly.human.HumanMob;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.SettlerBedReservationSystem;

@DSMethodPatch(target = HumanMob.class, name = "applyLoadData", arguments = {LoadData.class})
public class HumanBedReservationLoadPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This HumanMob human, @Advice.Argument(0) LoadData save) {
		SettlerBedReservationSystem.applyLoadData(human, save);
	}
}
