package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.ObjectUserActive;
import necesse.entity.mobs.ai.behaviourTree.Blackboard;
import necesse.entity.mobs.ai.behaviourTree.leaves.HumanSleepAINode;
import necesse.entity.mobs.friendly.human.GuardHumanMob;
import necesse.entity.mobs.friendly.human.HumanMob;
import net.bytebuddy.asm.Advice;
import opusliews.guard.GuardDutySystem;

@DSMethodPatch(
		target = HumanSleepAINode.class,
		name = "tickNode",
		arguments = {HumanMob.class, Blackboard.class}
)
public class GuardDutyImmediateWakePatch {
	@Advice.OnMethodEnter
	public static void onEnter(
			@Advice.Argument(0) HumanMob mob,
			@Advice.FieldValue("active") ObjectUserActive activeBed
	) {
		if (!(mob instanceof GuardHumanMob)) {
			return;
		}

		GuardHumanMob guard = (GuardHumanMob)mob;

		if (!GuardDutySystem.usesNightSchedule(guard)
				|| !guard.getWorldEntity().isNight()
				|| guard.isHiding) {
			return;
		}

		// Only leave the bed this node put the guard in, not a chair or other object in use.
		if (activeBed != null && guard.objectUser == activeBed) {
			activeBed.stopUsing();
		}
	}
}