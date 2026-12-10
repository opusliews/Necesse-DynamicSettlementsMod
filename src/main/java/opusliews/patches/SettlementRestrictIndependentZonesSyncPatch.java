package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.gfx.forms.presets.containerComponent.settlement.SettlementRestrictForm;
import net.bytebuddy.asm.Advice;
import opusliews.network.PacketSettlementIndependentZonesRequest;

@DSMethodPatch(target = SettlementRestrictForm.class, name = "init", arguments = {})
public class SettlementRestrictIndependentZonesSyncPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This SettlementRestrictForm form) {
		if (form != null && form.client != null && form.client.network != null) {
			form.client.network.sendPacket(new PacketSettlementIndependentZonesRequest(form.container.getSettlementUniqueID()));
		}
	}
}
