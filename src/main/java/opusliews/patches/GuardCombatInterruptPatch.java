package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.friendly.human.GuardHumanMob;
import necesse.entity.mobs.friendly.human.HumanMob;
import net.bytebuddy.asm.Advice;
import opusliews.guard.GuardFatigueSystem;
import opusliews.guard.GuardNeedsSystem;

/** Vanilla settlers finish their current job before they react to an enemy. Guards on duty drop it and fight. */
@DSMethodPatch(target = HumanMob.class, name = "serverTick", arguments = {})
public class GuardCombatInterruptPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This HumanMob mob) {
		if (!(mob instanceof GuardHumanMob) || !mob.hasActiveJob()) return;
		GuardHumanMob guard = (GuardHumanMob)mob;
		if (!GuardFatigueSystem.isScheduledRestPeriod(guard) && GuardNeedsSystem.isInCombat(guard)) guard.cancelJob();
	}
}
