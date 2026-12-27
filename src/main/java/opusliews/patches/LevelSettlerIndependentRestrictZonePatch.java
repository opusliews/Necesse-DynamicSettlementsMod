package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.level.maps.levelData.settlementData.LevelSettler;
import net.bytebuddy.asm.Advice;
import opusliews.zones.SettlementIndependentZoneSystem;

/**
 * Vanilla resets a settler to unrestricted when the zone is not in its own list.
 * Zones created on cave levels are stored by the mod, so keep the assignment while they exist.
 */
@DSMethodPatch(target = LevelSettler.class, name = "getRestrictZoneUniqueID", arguments = {})
public class LevelSettlerIndependentRestrictZonePatch {
	@Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
	public static int onEnter(@Advice.This LevelSettler levelSettler) {
		int uniqueID = levelSettler.restrictZoneUniqueID;
		return SettlementIndependentZoneSystem.isCustomRestrictZone(levelSettler.data, uniqueID) ? uniqueID : 0;
	}

	@Advice.OnMethodExit
	public static void onExit(@Advice.Enter int customUniqueID, @Advice.Return(readOnly = false) int result) {
		if (customUniqueID != 0) result = customUniqueID;
	}
}
