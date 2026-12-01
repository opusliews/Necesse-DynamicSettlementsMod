package opusliews.crafting;

import necesse.entity.mobs.Mob;
import necesse.entity.mobs.friendly.human.HumanMob;
import necesse.level.maps.Level;

/**
 * Decides when a settler can work on crafting task boards.
 * Settlers craft outside their resting time: during the day for most settlers, and at night for
 * nocturnal ones (e.g. the Insomniac personality), matching vanilla HumanMob.isRestingTime().
 */
public final class CraftingWorkSchedule {
	private CraftingWorkSchedule() {
	}

	/** True if this mob should not take or continue crafting work right now. */
	public static boolean isResting(Mob mob, Level level) {
		if (mob instanceof HumanMob) return ((HumanMob)mob).isRestingTime();
		Level mobLevel = mob != null && mob.getLevel() != null ? mob.getLevel() : level;
		return mobLevel == null || mobLevel.getWorldEntity().isNight();
	}

	/** True if the mob with this unique ID should not take or continue crafting work right now. */
	public static boolean isResting(Level level, int uniqueID) {
		if (level == null) return true;
		Mob mob = (Mob)level.entityManager.mobs.get(uniqueID, false);
		return isResting(mob, level);
	}

	/** True if any settler on the level is currently awake for work, so crafting planning is useful. */
	public static boolean anySettlerAwake(Level level) {
		if (level == null) return false;
		if (!level.getWorldEntity().isNight()) return true;
		for (Mob mob : level.entityManager.mobs) {
			if (mob instanceof HumanMob && !mob.removed()) {
				HumanMob human = (HumanMob)mob;
				if (human.isSettler() && !human.isRestingTime()) return true;
			}
		}
		return false;
	}
}
