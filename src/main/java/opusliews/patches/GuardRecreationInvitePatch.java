package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.friendly.human.GuardHumanMob;
import necesse.entity.mobs.friendly.human.HumanMob;
import necesse.level.maps.levelData.settlementData.NetworkSettlementData;
import net.bytebuddy.asm.Advice;
import opusliews.guard.GuardDutySystem;

/**
 * Invites skip the job search, and with it the one-at-a-time breaks of guards on night duty.
 * Those guards look for recreation themselves when they need it, so they can't be invited.
 */
@DSMethodPatch(target = HumanMob.class, name = "canBeInvitedToRecreation", arguments = {NetworkSettlementData.class})
public class GuardRecreationInvitePatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This HumanMob mob, @Advice.Return(readOnly = false) boolean result) {
		if (mob instanceof GuardHumanMob && GuardDutySystem.shouldBeOnGuardLevel((GuardHumanMob)mob)) result = false;
	}
}
