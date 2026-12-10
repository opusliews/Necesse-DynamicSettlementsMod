package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.Mob;
import net.bytebuddy.asm.Advice;
import opusliews.breaching.ZombieBreaching;

@DSMethodPatch(target = Mob.class, name = "serverTick", arguments = {})
public class ZombieBreachingServerTickPatch {
	@Advice.OnMethodEnter
	static void onEnter(@Advice.This Mob mob) {
		ZombieBreaching.serverTick(mob);
	}
}
