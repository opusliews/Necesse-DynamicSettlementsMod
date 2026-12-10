package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.gfx.forms.presets.containerComponent.settlement.SettlementAssignWorkForm;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.SettlementStorageAssignUI;

@DSMethodPatch(target = SettlementAssignWorkForm.class, name = "startAssignStorageTool", arguments = {})
public class SettlementAssignWorkStorageToolPatch {
	@Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
	public static boolean onEnter(@Advice.This SettlementAssignWorkForm form) {
		return SettlementStorageAssignUI.startAssignTool(form);
	}
}
