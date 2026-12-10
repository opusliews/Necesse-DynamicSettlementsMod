package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.engine.world.WorldEntity;
import net.bytebuddy.asm.Advice;
import opusliews.sleep.SleepWarningSystem;

@DSMethodPatch(target = WorldEntity.class, name = "preventSleep", arguments = {})
public class WorldEntityRaidPreventSleepPatch {
	@Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
	public static boolean onEnter() {
		return SleepWarningSystem.shouldSuppressRaidPreventSleep();
	}
}
