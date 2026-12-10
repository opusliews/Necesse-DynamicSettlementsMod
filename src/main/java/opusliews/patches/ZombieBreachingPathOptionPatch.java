package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.Mob;
import necesse.entity.mobs.PathDoorOption;
import net.bytebuddy.asm.Advice;
import opusliews.breaching.ZombieBreaching;

@DSMethodPatch(target = Mob.class, name = "getPathDoorOption", arguments = {})
public class ZombieBreachingPathOptionPatch {
	@Advice.OnMethodExit
	static void onExit(@Advice.This Mob mob, @Advice.Return(readOnly = false) PathDoorOption result) {
		if (ZombieBreaching.isZombie(mob) && mob.getLevel() != null) {
			result = ZombieBreaching.getState(mob).pathDoorOption;
		}
	}
}
