package opusliews.multilevelsettlement;

import necesse.engine.registries.SettlerThoughtRegistry;
import necesse.entity.mobs.friendly.human.HumanMob;
import necesse.entity.mobs.job.JobTypeHandler;
import necesse.level.maps.Level;
import necesse.level.maps.levelData.jobs.AbstractLevelJob;
import necesse.level.maps.levelData.settlementData.settler.personalities.SettlerPersonality;
import necesse.level.maps.levelData.settlementData.settler.thoughts.SimpleSettlerThought;

/** Extra happiness for Indoorsy settlers who work underground, on top of their normal bonus for indoor jobs. */
public final class IndoorsyUndergroundBonus {
	public static final String thoughtStringID = "dsindoorsyunderground";
	public static final int happinessModifier = 10;
	/** Same duration as the vanilla indoor job thought. */
	private static final float thoughtDurationSeconds = 1800.0F;

	private IndoorsyUndergroundBonus() {
	}

	public static void registerThought(SettlerPersonality personality) {
		SettlerThoughtRegistry.registerSettlerThought(thoughtStringID,
				new SimpleSettlerThought("settlement", "indoorsyunderground", happinessModifier, 1).setPersonalitySubmitter(personality));
	}

	public static void onPerformedJob(SettlerPersonality personality, AbstractLevelJob job, JobTypeHandler.TypePriority priority) {
		// Same rule as vanilla: only real work counts, not eating or recreation.
		if (priority == null || !priority.type.canChangePriority) return;
		HumanMob mob = personality.mob;
		Level level = job.getLevel() == null ? mob.getLevel() : job.getLevel();
		if (level == null || !level.isCave) return;
		// Limited to one stack: the bonus is flat and every job restarts its duration.
		mob.getActiveThoughts().addThoughtSeconds(thoughtStringID, thoughtDurationSeconds);
	}
}
