package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.gfx.forms.presets.containerComponent.settlement.SettlementSettingsForm;
import net.bytebuddy.asm.Advice;
import opusliews.forms.SettlementSleepSettingsFormSystem;

@DSMethodPatch(target = SettlementSettingsForm.class, name = "dispose", arguments = {})
public class SettlementSleepSettingsFormDisposePatch {
	@Advice.OnMethodEnter
	public static void onEnter(@Advice.This SettlementSettingsForm form) {
		SettlementSleepSettingsFormSystem.onDisposed(form);
	}
}
