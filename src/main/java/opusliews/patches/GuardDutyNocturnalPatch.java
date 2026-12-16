package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.friendly.human.GuardHumanMob;
import necesse.entity.mobs.friendly.human.HumanMob;
import net.bytebuddy.asm.Advice;
import opusliews.guard.GuardDutySystem;

/**
 * A guard's day/night rhythm comes only from the assigned duty, never from personalities.
 * Vanilla derives sleep, job search, hunger, recreation and strikes from isNocturnal(), so night-duty
 * guards live exactly like nocturnal settlers, and a day-duty Insomniac guard lives like everyone else.
 */
@DSMethodPatch(target = HumanMob.class, name = "isNocturnal", arguments = {})
public class GuardDutyNocturnalPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This HumanMob mob, @Advice.Return(readOnly = false) boolean result) {
		if (mob instanceof GuardHumanMob) {
			result = GuardDutySystem.isNightDuty((GuardHumanMob)mob);
		}
	}
}
