package opusliews.patches;

import necesse.engine.localization.message.LocalMessage;
import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.friendly.human.GuardHumanMob;
import necesse.entity.mobs.friendly.human.HumanMob;
import net.bytebuddy.asm.Advice;
import opusliews.guard.GuardDutySystem;
import opusliews.guard.GuardNeedsSystem;

@DSMethodPatch(target = HumanMob.class, name = "serverTick", arguments = {})
public class GuardDutyActivityPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This HumanMob mob) {
		if (!(mob instanceof GuardHumanMob)) {
			return;
		}

		GuardHumanMob guard = (GuardHumanMob)mob;
		if (!GuardDutySystem.usesNightSchedule(guard)) {
			return;
		}

		if (!guard.getWorldEntity().isNight()) {
			if (guard.objectUser != null) {
				guard.setActivity("guardduty", 5000, new LocalMessage("activities", "resting"));
			}
			return;
		}

		// Working, eating and fighting guards keep the activity text of what they are doing.
		if (GuardDutySystem.shouldPatrol(guard) && !guard.hasActiveJob() && !GuardNeedsSystem.isInCombat(guard)) {
			guard.setActivity("guardduty", 5000, new LocalMessage("activities", "guardpatrolling"));
		}
	}
}
