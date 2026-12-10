package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.friendly.human.HumanMob;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.SettlementLevelPreferenceSystem;

@DSMethodPatch(target = HumanMob.class, name = "init", arguments = {})
public class HumanMobLevelPreferenceGenerationPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This HumanMob human) {
		SettlementLevelPreferenceSystem.initializeGeneratedPreference(human);
	}
}
