package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.gfx.forms.presets.containerComponent.settlement.SettlementAssignWorkForm;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.SettlementLadderAssignUI;
import opusliews.multilevelsettlement.SettlementStorageAssignUI;
import opusliews.multilevelsettlement.SettlementWorkstationAssignUI;

@DSMethodPatch(target = SettlementAssignWorkForm.class, name = "init", arguments = {})
public class SettlementAssignWorkLadderInitPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This SettlementAssignWorkForm form) {
		SettlementLadderAssignUI.onInit(form);
		SettlementStorageAssignUI.onInit(form);
		SettlementWorkstationAssignUI.onInit(form);
	}
}
