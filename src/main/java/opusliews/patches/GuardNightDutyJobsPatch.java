package opusliews.patches;

import java.util.function.Consumer;
import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.friendly.human.HumanMob;
import net.bytebuddy.asm.Advice;
import opusliews.guard.GuardNeedsSystem;

/** Guards on night duty do not work at night: they only search for food, and for recreation when they need it. */
@DSMethodPatch(target = HumanMob.class, name = "findJob", arguments = {boolean.class, Consumer.class})
public class GuardNightDutyJobsPatch {
	@Advice.OnMethodEnter
	public static void onEnter(
			@Advice.This HumanMob mob,
			@Advice.Argument(value = 1, readOnly = false) Consumer finderMod
	) {
		finderMod = GuardNeedsSystem.limitNightDutyJobs(mob, finderMod);
	}
}
