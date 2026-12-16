package opusliews.jobs;

import necesse.entity.mobs.friendly.human.HumanMob;
import opusliews.hunger.SettlerStarvationSystem;

/**
 * Vanilla jobs are short, so settlers get to eat, relax and sleep between them.
 * Long mod jobs use this to know when to stop and let the vanilla job search choose again.
 */
public final class SettlerWorkBreaks {
	private SettlerWorkBreaks() {
	}

	/** Same rule as HumanMob.findJob: no work while resting, unless in a party or under orders. */
	/**
	 * Vanilla credits work to personalities once per job, and every credit stacks happiness. The mod's crafting,
	 * construction and patrols run continuously, so they count as one job per minute instead of one per item.
	 */
	public static final long workCreditInterval = 60000L;

	public static boolean shouldRest(HumanMob human) {
		return human.isRestingTime() && !human.adventureParty.isInAdventureParty() && !human.hasCommandOrders();
	}

	public static boolean wantsBreak(HumanMob human) {
		return human.canDoRecreationJobs() && human.wantsToDoRecreation()
				|| SettlerStarvationSystem.shouldConsumeFood(human) && SettlerStarvationSystem.hasAccessibleFoodAnyLevel(human);
	}
}
