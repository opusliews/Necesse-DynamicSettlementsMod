package opusliews.patches;

import opusliews.patching.DSConstructorPatch;
import necesse.entity.mobs.Mob;
import necesse.entity.mobs.ai.behaviourTree.AINode;
import necesse.entity.mobs.ai.behaviourTree.AINodeResult;
import necesse.entity.mobs.ai.behaviourTree.BehaviourTreeAI;
import necesse.entity.mobs.ai.behaviourTree.Blackboard;
import necesse.entity.mobs.ai.behaviourTree.composites.SequenceAINode;
import necesse.entity.mobs.ai.behaviourTree.trees.HumanAI;
import necesse.entity.mobs.ai.behaviourTree.trees.ItemAttackerChaserAINode;
import necesse.entity.mobs.ai.behaviourTree.util.AIMover;
import necesse.entity.mobs.friendly.human.GuardHumanMob;
import net.bytebuddy.asm.Advice;
import opusliews.breaching.WarningBellSystem;
import opusliews.guard.GuardLevelAssignmentSystem;
import opusliews.guard.NightGuardPatrolAINode;
import opusliews.multilevelsettlement.SettlementCrossLevelGuardCombatSystem;
import opusliews.sleep.GuardWakePlayerAINode;

@DSConstructorPatch(target = BehaviourTreeAI.class, arguments = {Mob.class, AINode.class, AIMover.class})
public class WarningBellGuardAIPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.Argument(0) Mob mob, @Advice.Argument(1) AINode tree) {
		if (!(mob instanceof GuardHumanMob) || !(tree instanceof HumanAI)) {
			return;
		}

		HumanAI root = (HumanAI)tree;
		SequenceAINode warningBellCombat = new SequenceAINode();
		warningBellCombat.addChild(new WarningBellTargetAINode());
		warningBellCombat.addChild(new ItemAttackerChaserAINode());
		root.addChildBefore(root.humanJobsFollowAINode, warningBellCombat);

		SequenceAINode crossLevelCombat = new SequenceAINode();
		crossLevelCombat.addChild(new CrossLevelGuardCombatAINode());
		crossLevelCombat.addChild(new ItemAttackerChaserAINode());
		root.addChildBefore(root.humanJobsFollowAINode, crossLevelCombat);

		root.addChildBefore(root.humanJobsFollowAINode, new GuardWakePlayerAINode());

		// Night duty is what guards do when they have nothing else to do, like wandering is for other settlers.
		root.addChildBefore(root.wanderHomeAtRaidAINode, new DutyRelocationAINode());
		root.addChildBefore(root.wanderHomeAtRaidAINode, new NightGuardPatrolAINode());
	}

	public static class DutyRelocationAINode extends AINode {
		@Override
		protected void onRootSet(AINode root, Mob mob, Blackboard blackboard) {
		}

		@Override
		public void init(Mob mob, Blackboard blackboard) {
		}

		@Override
		public AINodeResult tick(Mob mob, Blackboard blackboard) {
			return SettlementCrossLevelGuardCombatSystem.tickDutyRelocation((GuardHumanMob)mob, blackboard, this);
		}
	}

	public static class CrossLevelGuardCombatAINode extends AINode {
		@Override
		protected void onRootSet(AINode root, Mob mob, Blackboard blackboard) {
		}

		@Override
		public void init(Mob mob, Blackboard blackboard) {
		}

		@Override
		public AINodeResult tick(Mob mob, Blackboard blackboard) {
			return SettlementCrossLevelGuardCombatSystem.tick((GuardHumanMob)mob, blackboard, this);
		}

		@Override
		public void onInterruptRunning(Mob mob, Blackboard blackboard) {
			SettlementCrossLevelGuardCombatSystem.clear((GuardHumanMob)mob, blackboard, "AI branch interrupted");
		}
	}

	public static class WarningBellTargetAINode extends AINode {
		@Override
		protected void onRootSet(AINode root, Mob mob, Blackboard blackboard) {
		}

		@Override
		public void init(Mob mob, Blackboard blackboard) {
		}

		@Override
		public AINodeResult tick(Mob mob, Blackboard blackboard) {
			GuardHumanMob guard = (GuardHumanMob)mob;
			if (!guard.isSettlerOnCurrentLevel() || guard.hasCommandOrders() || !GuardLevelAssignmentSystem.isOnAssignedLevel(guard)) {
				return AINodeResult.FAILURE;
			}

			Mob target = WarningBellSystem.getGuardTargetMob(guard);
			if (target == null || target.removed() || target.getHealth() <= 0 || !target.isSamePlace(guard)) {
				return AINodeResult.FAILURE;
			}

			blackboard.put("currentTarget", target);
			return AINodeResult.SUCCESS;
		}
	}
}
