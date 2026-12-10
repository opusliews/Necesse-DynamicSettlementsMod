package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.friendly.human.HumanMob;
import net.bytebuddy.asm.Advice;
import opusliews.settler.HaulingHappinessSpeedSystem;

@DSMethodPatch(target = HumanMob.class, name = "serverTick", arguments = {})
public class HaulingHappinessSpeedPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This HumanMob human) {
		HaulingHappinessSpeedSystem.serverTick(human);
	}
}
