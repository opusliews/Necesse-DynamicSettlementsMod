package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.engine.world.worldData.SettlersWorldData;
import necesse.entity.mobs.friendly.human.HumanMob;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.SettlementCrossLevelCommandSystem;

@DSMethodPatch(target = SettlersWorldData.class, name = "getSettler", arguments = {int.class})
public class CrossLevelCommandRemoteSettlerLookupPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.Argument(0) int uniqueID, @Advice.Return(readOnly = false) HumanMob result) {
		HumanMob loadedSettler = SettlementCrossLevelCommandSystem.resolveCommandSettler(uniqueID);
		if (loadedSettler != null) result = loadedSettler;
	}
}
