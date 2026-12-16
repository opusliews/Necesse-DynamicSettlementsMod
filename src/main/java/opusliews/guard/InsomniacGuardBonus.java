package opusliews.guard;

import necesse.entity.mobs.friendly.human.GuardHumanMob;
import necesse.level.maps.levelData.settlementData.settler.personalities.InsomniacSettlerPersonality;
import necesse.level.maps.levelData.settlementData.settler.personalities.SettlerPersonality;

/**
 * Patrolling at night is night work, but it is not a job, so vanilla never credits it to Insomniacs.
 * Day-duty Insomniac guards simply do not get the bonus, there is no penalty.
 */
public final class InsomniacGuardBonus {
	private InsomniacGuardBonus() {
	}

	public static void onPatrolPointReached(GuardHumanMob guard) {
		if (!guard.isServer() || !guard.getWorldEntity().isNight()) return;
		for (SettlerPersonality personality : guard.getPersonalities()) {
			if (!(personality instanceof InsomniacSettlerPersonality)) continue;
			String thoughtID = personality.getStringID() + "_task";
			guard.getActiveThoughts().addThoughtSeconds(thoughtID, (float)InsomniacSettlerPersonality.SECONDS_THOUGHT_DURATION);
			guard.getActiveThoughts().clearStacksAbove(thoughtID, InsomniacSettlerPersonality.MAX_THOUGHT_STACKS);
		}
	}
}
