package opusliews.party;

import java.util.Map;
import java.util.WeakHashMap;
import necesse.entity.mobs.friendly.human.HumanMob;

/**
 * Suspends a settler's strike while it is in an adventure party, and resumes it afterwards.
 * Vanilla's end-strike countdown clears every order each tick, party included, so a striking
 * settler could never stay in a party. Suspending (instead of ending) keeps the strike's
 * consequences: the remaining strike time resumes when the settler leaves the party, and vanilla
 * then ends it early on its own if the settler is no longer unhappy.
 */
public final class AdventurePartyStrikeSystem {
	private static final Map<HumanMob, Integer> suspended = new WeakHashMap<>();

	private AdventurePartyStrikeSystem() {
	}

	/** Called at the start of HumanMob.serverTick (server thread). */
	public static void tick(HumanMob human) {
		boolean inParty = human.adventureParty.isInAdventureParty();
		if (inParty) {
			if (human.endStrikeBuffer > 0 || human.isOnStrike()) {
				suspended.merge(human, Math.max(human.endStrikeBuffer, 0), Math::max);
				human.endStrikeBuffer = 0;
				human.isOnStrike.set(false);
			}
		} else {
			Integer remaining = suspended.remove(human);
			if (remaining != null && remaining > 0 && !human.removed()) {
				human.isOnStrike.set(true);
				human.endStrikeBuffer = remaining;
			}
		}
	}

	public static boolean isSuspended(HumanMob human) {
		return suspended.containsKey(human);
	}
}
