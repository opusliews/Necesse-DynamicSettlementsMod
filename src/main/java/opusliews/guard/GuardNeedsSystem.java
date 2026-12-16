package opusliews.guard;

import java.util.function.Consumer;
import java.util.function.Predicate;
import necesse.engine.registries.JobTypeRegistry;
import necesse.entity.mobs.friendly.human.HumanMob;
import necesse.entity.mobs.job.JobFinder;
import necesse.level.maps.levelData.jobs.AbstractLevelJob;
import necesse.level.maps.levelData.jobs.ChatWithOtherLevelJob;
import necesse.level.maps.levelData.jobs.ConsumeFoodLevelJob;
import necesse.entity.mobs.Mob;
import necesse.entity.mobs.friendly.human.GuardHumanMob;
import necesse.entity.mobs.job.JobSequence;
import necesse.entity.mobs.job.activeJob.ActiveJob;
import necesse.entity.mobs.job.activeJob.SlowlyConsumeItemActiveJob;
import opusliews.hunger.SettlerStarvationSystem;
import opusliews.multilevelsettlement.SettlementCrossLevelGuardCombatSystem;

/**
 * Tells what a guard is busy with. Guards eat, relax and work through the vanilla job AI on their
 * duty schedule, so this only reads the current job.
 */
public final class GuardNeedsSystem {
	public enum BreakType {
		NONE,
		RECREATION,
		HUNGER
	}

	private GuardNeedsSystem() {
	}

	public static BreakType getBreakType(GuardHumanMob guard) {
		if (guard == null || guard.ai == null) return BreakType.NONE;
		JobSequence sequence = (JobSequence)guard.ai.blackboard.getObject(JobSequence.class, "currentJobSequence");
		if (sequence == null) return BreakType.NONE;
		if (sequence.isRecreationJob()) return BreakType.RECREATION;
		ActiveJob job = (ActiveJob)guard.ai.blackboard.getObject(ActiveJob.class, "currentJob");
		return job instanceof SlowlyConsumeItemActiveJob || SettlerStarvationSystem.isEmergencyEating(guard)
				? BreakType.HUNGER
				: BreakType.NONE;
	}

	public static boolean isOnBreak(GuardHumanMob guard) {
		return getBreakType(guard) != BreakType.NONE;
	}

	/**
	 * While on night duty, limits the job search to eating and needed recreation, one guard at a time.
	 * Other searches are returned unchanged.
	 */
	public static Consumer limitNightDutyJobs(HumanMob mob, Consumer finderMod) {
		if (!(mob instanceof GuardHumanMob) || !GuardDutySystem.shouldBeOnGuardLevel((GuardHumanMob)mob)) return finderMod;
		boolean wantsRecreation = mob.wantsToDoRecreation();
		// Starving guards never wait for their turn.
		boolean canTakeBreak = SettlerStarvationSystem.isEmergencyEating(mob) || !isOtherNightGuardOnBreak((GuardHumanMob)mob);
		return finderObject -> {
			JobFinder finder = (JobFinder)finderObject;
			if (finderMod != null) finderMod.accept(finder);
			Predicate<AbstractLevelJob> existingPredicate = finder.levelJobPredicate;
			finder.levelJobPredicate = job -> canTakeBreak
					&& (existingPredicate == null || existingPredicate.test(job))
					&& (job instanceof ConsumeFoodLevelJob
					|| wantsRecreation
					&& job.jobType.getID() == JobTypeRegistry.recreationID
					&& !(job instanceof ChatWithOtherLevelJob));
		};
	}

	/**
	 * Breaks are staggered per settlement level, so a settlement with several night guards is never left unguarded.
	 * Guards on night duty only have break jobs, so any job sequence (including fetching food) is a break.
	 */
	private static boolean isOtherNightGuardOnBreak(GuardHumanMob guard) {
		if (guard.getLevel() == null) return false;
		int settlementUniqueID = guard.getSettlementUniqueID();
		return guard.getLevel().entityManager.mobs.stream()
				.filter(mob -> mob != guard && mob instanceof GuardHumanMob)
				.map(mob -> (GuardHumanMob)mob)
				.anyMatch(other -> !other.removed()
						&& other.ai != null
						&& other.getSettlementUniqueID() == settlementUniqueID
						&& GuardDutySystem.shouldBeOnGuardLevel(other)
						&& other.ai.blackboard.getObject(JobSequence.class, "currentJobSequence") != null
						&& !isInCombat(other));
	}

	public static void interruptBreak(GuardHumanMob guard) {
		if (guard != null && guard.isServer()) guard.cancelJob();
	}

	public static boolean isInCombat(GuardHumanMob guard) {
		if (guard == null) return false;
		if (SettlementCrossLevelGuardCombatSystem.isResponding(guard)) return true;
		if (guard.ai == null) return false;
		return isLivingTargetForGuard(guard, (Mob)guard.ai.blackboard.getObject(Mob.class, "currentTarget"))
				|| isLivingTargetForGuard(guard, (Mob)guard.ai.blackboard.getObject(Mob.class, "chaserTarget"));
	}

	private static boolean isLivingTargetForGuard(GuardHumanMob guard, Mob target) {
		return target != null
				&& !target.removed()
				&& target.getHealth() > 0
				&& target.isSamePlace(guard);
	}
}
