package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.Attacker;
import necesse.entity.mobs.PlayerMob;
import net.bytebuddy.asm.Advice;
import opusliews.deephole.DeepHoleSystem;
import opusliews.trapdoor.TrapdoorSystem;

@DSMethodPatch(target = PlayerMob.class, name = "canBeHit", arguments = {Attacker.class})
public class TrapdoorPlayerCanBeHitPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This PlayerMob player, @Advice.Return(readOnly = false) boolean result) {
		if (TrapdoorSystem.isHidden(player) || DeepHoleSystem.isTransitioning(player)) result = false;
	}
}
