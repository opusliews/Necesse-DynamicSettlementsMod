package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.friendly.human.HumanMob;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.SettlementCrossLevelCommandSystem;

@DSMethodPatch(target = HumanMob.class, name = "serverTick", arguments = {})
public class CrossLevelCommandServerTickPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This HumanMob human) {
		SettlementCrossLevelCommandSystem.restoreFollowAfterServerTick(human);
		SettlementCrossLevelCommandSystem.restoreAttackAfterServerTick(human);
	}
}
