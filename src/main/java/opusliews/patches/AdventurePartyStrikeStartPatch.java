package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.friendly.human.HumanMob;
import net.bytebuddy.asm.Advice;

/**
 * Settlers in an adventure party don't start strikes. Vanilla clears every order while a
 * strike is active, including party membership, so an unhappy companion would silently walk home.
 * Skipping the method makes it return false ("no strike started").
 */
@DSMethodPatch(target = HumanMob.class, name = "attemptStartStrike", arguments = {boolean.class})
public class AdventurePartyStrikeStartPatch {
	@Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
	public static boolean onEnter(@Advice.This HumanMob human) {
		return human.adventureParty.isInAdventureParty();
	}
}
