package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.engine.util.gameAreaSearch.GameAreaStream;
import necesse.entity.mobs.ai.behaviourTree.trees.HumanTargetFinderAI;
import necesse.entity.mobs.ai.behaviourTree.util.TargetFinderDistance;
import necesse.entity.mobs.friendly.human.GuardHumanMob;
import necesse.entity.mobs.friendly.human.HumanMob;
import net.bytebuddy.asm.Advice;
import opusliews.guard.GuardTargeting;

@DSMethodPatch(
		target = HumanTargetFinderAI.class,
		name = "streamHumanAITargets",
		arguments = {HumanMob.class, TargetFinderDistance.class}
)
public class GuardTargetStreamPatch {
	@Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
	public static GameAreaStream onEnter(@Advice.Argument(0) HumanMob mob, @Advice.Argument(1) TargetFinderDistance distance) {
		return mob instanceof GuardHumanMob ? GuardTargeting.streamTargets((GuardHumanMob)mob, distance) : null;
	}

	@Advice.OnMethodExit
	public static void onExit(@Advice.Enter GameAreaStream stream, @Advice.Return(readOnly = false) GameAreaStream result) {
		if (stream != null) result = stream;
	}
}
