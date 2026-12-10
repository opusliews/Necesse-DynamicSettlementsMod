package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.Mob;
import net.bytebuddy.asm.Advice;
import opusliews.farming.FarmlandTramplingSystem;

@DSMethodPatch(target = Mob.class, name = "serverTick", arguments = {})
public class FarmlandTramplingMobTickPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This Mob mob) {
		FarmlandTramplingSystem.serverTick(mob);
	}
}
