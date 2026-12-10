package opusliews.patches;

import java.util.HashSet;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.Attacker;
import necesse.entity.mobs.PlayerMob;
import net.bytebuddy.asm.Advice;
import opusliews.earlygame.FirstNightDeathSkipSystem;
import opusliews.progression.EarlyHealthProgressionSystem;

@DSMethodPatch(target = PlayerMob.class, name = "onDeath", arguments = {Attacker.class, HashSet.class})
public class PlayerMobEarlyProgressionDeathPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This PlayerMob player, @Advice.Argument(0) Attacker attacker) {
		EarlyHealthProgressionSystem.onPlayerDeath(player);
		FirstNightDeathSkipSystem.onPlayerDeath(player, attacker);
	}
}
