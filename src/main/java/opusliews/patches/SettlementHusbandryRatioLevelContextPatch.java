package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.level.maps.levelData.settlementData.SettlementWorkZoneManager;
import necesse.level.maps.levelData.settlementData.zones.SettlementHusbandryZone;
import net.bytebuddy.asm.Advice;
import opusliews.zones.SettlementWorkZoneLevelContextSupport;
import opusliews.zones.SettlementWorkZonePersistenceSupport;

@DSMethodPatch(target = SettlementHusbandryZone.class, name = "setSlaughterMaleRatio", arguments = {float.class})
public class SettlementHusbandryRatioLevelContextPatch {
	@Advice.OnMethodEnter
	public static void onEnter(
			@Advice.FieldValue("manager") SettlementWorkZoneManager manager,
			@Advice.Local("contextToken") SettlementWorkZoneLevelContextSupport.ContextToken contextToken
	) {
		contextToken = SettlementWorkZoneLevelContextSupport.begin(manager, "husbandry-gender-ratio");
	}

	@Advice.OnMethodExit(onThrowable = Throwable.class)
	public static void onExit(
			@Advice.This SettlementHusbandryZone zone,
			@Advice.FieldValue("manager") SettlementWorkZoneManager manager,
			@Advice.Local("contextToken") SettlementWorkZoneLevelContextSupport.ContextToken contextToken,
			@Advice.Thrown Throwable thrown
	) {
		try {
			if (thrown == null) SettlementWorkZonePersistenceSupport.persistAndBroadcast(zone, manager);
		}
		finally {
			SettlementWorkZoneLevelContextSupport.end(contextToken);
		}
	}
}
