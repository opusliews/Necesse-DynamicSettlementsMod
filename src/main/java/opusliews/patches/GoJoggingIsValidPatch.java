package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.level.maps.levelData.jobs.GoJoggingTileLevelJob;
import necesse.level.maps.levelData.jobs.RoamingRecreationTileLevelJob;
import net.bytebuddy.asm.Advice;

/**
 * Since Necesse 1.4.0 isValid() lives in RoamingRecreationTileLevelJob
 * and requires the tile to be outside, which is never true in caves.
 */
@DSMethodPatch(target = RoamingRecreationTileLevelJob.class, name = "isValid", arguments = {})
public class GoJoggingIsValidPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This RoamingRecreationTileLevelJob job, @Advice.Return(readOnly = false) boolean result) {
		if (!result
				&& job instanceof GoJoggingTileLevelJob
				&& job.getLevel() != null
				&& job.getLevel().isCave
				&& GoJoggingTileLevelJob.isJoggingTerrain(job.getLevel(), job.tileX, job.tileY)) {
			result = !job.isRemoved();
		}
	}
}
