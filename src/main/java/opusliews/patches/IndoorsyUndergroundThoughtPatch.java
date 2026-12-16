package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.level.maps.levelData.settlementData.settler.personalities.IndoorsySettlerPersonality;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.IndoorsyUndergroundBonus;

@DSMethodPatch(target = IndoorsySettlerPersonality.class, name = "onRegistered", arguments = {})
public class IndoorsyUndergroundThoughtPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This IndoorsySettlerPersonality personality) {
		IndoorsyUndergroundBonus.registerThought(personality);
	}
}
