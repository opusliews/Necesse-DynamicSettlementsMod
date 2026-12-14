package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.friendly.human.HumanMob;
import net.bytebuddy.asm.Advice;
import opusliews.party.AdventurePartyStrikeSystem;

/** Suspends a strike while the settler is in an adventure party; see AdventurePartyStrikeSystem. */
@DSMethodPatch(target = HumanMob.class, name = "serverTick", arguments = {})
public class AdventurePartyStrikeSuspendPatch {
	@Advice.OnMethodEnter
	public static void onEnter(@Advice.This HumanMob human) {
		AdventurePartyStrikeSystem.tick(human);
	}
}
