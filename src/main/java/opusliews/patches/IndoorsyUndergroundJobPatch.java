package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.job.JobTypeHandler;
import necesse.level.maps.levelData.jobs.AbstractLevelJob;
import necesse.level.maps.levelData.settlementData.settler.personalities.IndoorsySettlerPersonality;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.IndoorsyUndergroundBonus;

@DSMethodPatch(
		target = IndoorsySettlerPersonality.class,
		name = "onPerformedJob",
		arguments = {AbstractLevelJob.class, JobTypeHandler.TypePriority.class}
)
public class IndoorsyUndergroundJobPatch {
	@Advice.OnMethodExit
	public static void onExit(
			@Advice.This IndoorsySettlerPersonality personality,
			@Advice.Argument(0) AbstractLevelJob job,
			@Advice.Argument(1) JobTypeHandler.TypePriority priority
	) {
		IndoorsyUndergroundBonus.onPerformedJob(personality, job, priority);
	}
}
