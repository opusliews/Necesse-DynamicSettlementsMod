package opusliews.guard;

import java.awt.Point;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import necesse.engine.gameLoop.tickManager.Performance;
import necesse.engine.util.ComputedValue;
import necesse.engine.util.GameMath;
import necesse.engine.util.gameAreaSearch.GameAreaStream;
import necesse.engine.util.pathfinding.PathResult;
import necesse.entity.mobs.Mob;
import necesse.entity.mobs.ai.behaviourTree.trees.HumanTargetFinderAI;
import necesse.entity.mobs.ai.behaviourTree.util.TargetFinderDistance;
import necesse.entity.mobs.ai.path.TilePathfinding;
import necesse.entity.mobs.friendly.human.GuardHumanMob;
import necesse.level.maps.levelData.settlementData.ZoneTester;
import opusliews.breaching.WarningBellSystem;
import opusliews.multilevelsettlement.SettlementLevelZoneSystem;
import opusliews.multilevelsettlement.SettlementMultiLevelSystem;
import opusliews.sleep.SleepWarningSystem;

/**
 * Guard specific rules for the vanilla human target finder.
 *
 * There must only ever be one target finder per guard: finders tick globally, outside of the AI tree
 * order, and write the same blackboard key, so a second one erases the targets the first one found.
 */
public final class GuardTargeting {
	private static final int newTargetTiles = 20;
	private static final int keepTargetTiles = 30;
	private static final long recentAttackerMs = 10000L;
	private static final Map<GuardHumanMob, RecentAttacker> recentAttackers = Collections.synchronizedMap(new WeakHashMap<>());

	private GuardTargeting() {
	}

	public static void registerAttacker(GuardHumanMob guard, Mob attacker) {
		if (guard == null || attacker == null || !guard.isServer()) return;
		recentAttackers.put(guard, new RecentAttacker(attacker.getUniqueID(), guard.getTime() + recentAttackerMs));
	}

	private static boolean isRecentAttacker(GuardHumanMob guard, Mob target) {
		RecentAttacker recent = recentAttackers.get(guard);
		return recent != null && recent.uniqueID == target.getUniqueID() && guard.getTime() < recent.expireTime;
	}

	/** Guards on patrol, and guards woken up by an attack, defend the area around them instead of around their bed. */
	public static boolean usesGuardRelativeTargeting(GuardHumanMob guard) {
		return !guard.hasCommandOrders()
				&& (GuardDutySystem.shouldPatrol(guard) || GuardFatigueSystem.isRestAwakenedByCombat(guard));
	}

	/** Returns whether the target is valid, or null if the vanilla rules should decide. */
	public static Boolean resolveTarget(HumanTargetFinderAI finder, GuardHumanMob guard, Mob target, ComputedValue zoneTester, boolean isNewTarget) {
		// Guards in a party or under direct orders always follow the vanilla rules, day and night.
		if (guard.hasCommandOrders()) return null;

		Mob warningTarget = WarningBellSystem.getGuardTargetMob(guard);
		if (warningTarget != null) return target == warningTarget;
		if (SleepWarningSystem.hasWakeAssignment(guard)) return false;

		boolean raid = SleepWarningSystem.isRaidActiveForGuard(guard);
		boolean awakened = GuardFatigueSystem.isRestAwakenedByCombat(guard);
		if (!raid && !awakened && GuardFatigueSystem.isScheduledRestPeriod(guard)) return false;

		// Guards working away from their assigned level only defend themselves there.
		if (SettlementMultiLevelSystem.get(guard.getSettlerSettlementServerData()) != null
				&& !GuardLevelAssignmentSystem.isOnAssignedLevel(guard)) {
			return isRecentAttacker(guard, target) && isWithin(guard, target, keepTargetTiles);
		}
		if (!usesGuardRelativeTargeting(guard)) return null;
		if (finder.humanAngerTargetAINode.enemies.contains(target)) return true;

		int maxDistance = isNewTarget ? newTargetTiles : keepTargetTiles;
		if (!isWithin(guard, target, maxDistance)) return false;
		if (isRecentAttacker(guard, target)) return true;
		ZoneTester zone = (ZoneTester)zoneTester.get();
		if (zone != null && !zone.containsTile(target.getTileX(), target.getTileY())) return false;
		return !isNewTarget || canReach(finder, guard, target, maxDistance + 5);
	}

	/** Returns the possible targets around the guard, or null if the vanilla search should be used. */
	public static GameAreaStream streamTargets(GuardHumanMob guard, TargetFinderDistance distance) {
		if (!usesGuardRelativeTargeting(guard)) return null;
		Point base = new Point(guard.getX(), guard.getY());
		return distance.streamMobsAndPlayersInRange(base, guard)
				.filter(targetObject -> {
					Mob target = (Mob)targetObject;
					return target.canTakeDamage() && target.canBeHit(guard);
				})
				.filter(guard.filterHumanTargets())
				.filter(targetObject -> {
					Mob target = (Mob)targetObject;
					return target.getDistance((float)base.x, (float)base.y) < (float)distance.getSearchDistance(guard, target);
				});
	}

	/** Zones are per settlement level, vanilla only knows about the surface one. */
	public static ComputedValue getZoneTester(GuardHumanMob guard, ComputedValue vanilla) {
		if (guard.hasCommandOrders() || SettlementLevelZoneSystem.getCurrentLevelJobRestriction(guard) == null) return vanilla;
		return new ComputedValue(() -> SettlementLevelZoneSystem.getCurrentLevelJobRestriction(guard));
	}

	private static boolean isWithin(GuardHumanMob guard, Mob target, int tiles) {
		return GameMath.squareDistance(
				(float)guard.getTileX(), (float)guard.getTileY(),
				(float)target.getTileX(), (float)target.getTileY()
		) <= (float)tiles;
	}

	private static boolean canReach(HumanTargetFinderAI finder, GuardHumanMob guard, Mob target, int maxTiles) {
		return (Boolean)Performance.record(guard.getLevel().tickManager(), "guardTarget", (Supplier)(() -> {
			BiPredicate isAtTarget = guard.canBeTargetedFromAdjacentTiles()
					? TilePathfinding.isAtOrAdjacentObject(target.getLevel(), target.getTileX(), target.getTileY())
					: null;
			TilePathfinding pathfinding = new TilePathfinding(
					guard.getLevel().tickManager(),
					guard.getLevel(),
					guard,
					isAtTarget,
					finder.getBlackboard().mover.getPathOptions(finder)
			);
			PathResult result = pathfinding.findPath(
					new Point(guard.getTileX(), guard.getTileY()),
					new Point(target.getTileX(), target.getTileY()),
					maxTiles
			);
			return result.foundTarget;
		}));
	}

	private static final class RecentAttacker {
		final int uniqueID;
		final long expireTime;

		RecentAttacker(int uniqueID, long expireTime) {
			this.uniqueID = uniqueID;
			this.expireTime = expireTime;
		}
	}
}
