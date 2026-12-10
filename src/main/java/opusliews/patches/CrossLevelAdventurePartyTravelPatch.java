package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.friendly.human.AdventurePartyHumanHandler;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.SettlementCrossLevelCommandSystem;

@DSMethodPatch(target = AdventurePartyHumanHandler.class, name = "serverTick", arguments = {})
public class CrossLevelAdventurePartyTravelPatch {
	@Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
	public static boolean onEnter(@Advice.FieldValue("mob") necesse.entity.mobs.friendly.human.HumanMob human) {
		return SettlementCrossLevelCommandSystem.shouldSuppressAdventurePartyTeleport(human);
	}
}
