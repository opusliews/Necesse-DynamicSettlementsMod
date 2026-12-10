package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.gfx.forms.presets.containerComponent.settlement.SettlementAssignWorkForm;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.SettlementWorkstationAssignUI;

@DSMethodPatch(target = SettlementAssignWorkForm.class, name = "startAssignWorkstationTool", arguments = {})
public class SettlementAssignWorkWorkstationToolPatch {
	@Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
	public static boolean onEnter(@Advice.This SettlementAssignWorkForm form) {
		return SettlementWorkstationAssignUI.startAssignTool(form);
	}
}
