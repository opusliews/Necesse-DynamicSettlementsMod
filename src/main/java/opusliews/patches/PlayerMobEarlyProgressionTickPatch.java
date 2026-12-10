package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.PlayerMob;
import net.bytebuddy.asm.Advice;
import opusliews.progression.EarlyHealthProgressionSystem;
import opusliews.progression.GuideProgressionSystem;

@DSMethodPatch(target = PlayerMob.class, name = "serverTick", arguments = {})
public class PlayerMobEarlyProgressionTickPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This PlayerMob player) {
		EarlyHealthProgressionSystem.serverTick(player);
		GuideProgressionSystem.serverTick(player);
	}
}
