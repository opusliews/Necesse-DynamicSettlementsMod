package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.friendly.human.HumanMob;
import net.bytebuddy.asm.Advice;
import opusliews.hunger.SettlerStarvationSystem;

@DSMethodPatch(target = HumanMob.class, name = "serverTick", arguments = {})
public class HumanMobStarvationServerTickPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This HumanMob human) {
		SettlerStarvationSystem.serverTick(human);
	}
}
