package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.engine.util.ComputedValue;
import necesse.entity.mobs.Mob;
import necesse.entity.mobs.ai.behaviourTree.trees.HumanTargetFinderAI;
import necesse.entity.mobs.friendly.human.GuardHumanMob;
import necesse.entity.mobs.friendly.human.HumanMob;
import net.bytebuddy.asm.Advice;
import opusliews.guard.GuardTargeting;

@DSMethodPatch(
		target = HumanTargetFinderAI.class,
		name = "isValidTarget",
		arguments = {HumanMob.class, Mob.class, boolean.class, boolean.class, ComputedValue.class, boolean.class}
)
public class GuardTargetValidityPatch {
	@Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
	public static Boolean onEnter(
			@Advice.This HumanTargetFinderAI finder,
			@Advice.Argument(0) HumanMob mob,
			@Advice.Argument(1) Mob target,
			@Advice.Argument(value = 4, readOnly = false) ComputedValue zoneTester,
			@Advice.Argument(5) boolean isNewTarget
	) {
		if (!(mob instanceof GuardHumanMob)) return null;
		GuardHumanMob guard = (GuardHumanMob)mob;
		zoneTester = GuardTargeting.getZoneTester(guard, zoneTester);
		return GuardTargeting.resolveTarget(finder, guard, target, zoneTester, isNewTarget);
	}

	@Advice.OnMethodExit
	public static void onExit(@Advice.Enter Boolean resolved, @Advice.Return(readOnly = false) boolean result) {
		if (resolved != null) result = resolved.booleanValue();
	}
}
