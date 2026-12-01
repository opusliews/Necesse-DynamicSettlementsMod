package opusliews.patches;

import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.entity.mobs.Mob;
import necesse.entity.mobs.PlayerMob;
import net.bytebuddy.asm.Advice;
import opusliews.deephole.DeepHoleSystem;
import opusliews.trapdoor.TrapdoorSystem;

/**
 * A player hidden under a closed trapdoor (or in a deep hole) is out of reach of mobs walking
 * over it, so vanilla mob collision pushing must not move them, or let them shove those mobs.
 */
@ModMethodPatch(target = PlayerMob.class, name = "canBePushed", arguments = {Mob.class})
public class TrapdoorPlayerBePushedPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This PlayerMob player, @Advice.Return(readOnly = false) boolean result) {
		if (result && (TrapdoorSystem.isHidden(player) || DeepHoleSystem.isTransitioning(player))) result = false;
	}
}
