package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.gfx.forms.presets.containerComponent.settlement.SettlementAssignWorkForm;
import necesse.level.maps.levelData.settlementData.zones.SettlementWorkZoneRegistry;
import net.bytebuddy.asm.Advice;
import opusliews.zones.SettlementWorkZoneClientUI;

@DSMethodPatch(target = SettlementAssignWorkForm.class, name = "startAssignFertilizeZoneTool", arguments = {})
public class SettlementAssignWorkFertilizeIndependentPatch {
	@Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
	public static boolean onEnter(@Advice.This SettlementAssignWorkForm form) {
		return SettlementWorkZoneClientUI.startTool(form, SettlementWorkZoneRegistry.FERTILIZE_ID);
	}
}
