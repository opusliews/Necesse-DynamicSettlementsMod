package opusliews.patches;

import necesse.gfx.forms.components.FormContentBox;
import necesse.gfx.forms.components.FormFlow;
import necesse.gfx.forms.presets.containerComponent.settlement.SettlementAssignWorkForm;
import net.bytebuddy.asm.Advice;
import opusliews.patching.DSMethodPatch;
import opusliews.reinforcement.ReinforceZoneUI;

@DSMethodPatch(target = SettlementAssignWorkForm.class, name = "setupButtons", arguments = {FormFlow.class, FormContentBox.class})
public class SettlementAssignWorkReinforcePatch {
	@Advice.OnMethodExit
	public static void onExit(
			@Advice.This SettlementAssignWorkForm form,
			@Advice.Argument(0) FormFlow flow,
			@Advice.Argument(1) FormContentBox content) {
		ReinforceZoneUI.addAssignButton(form, flow, content);
	}
}
