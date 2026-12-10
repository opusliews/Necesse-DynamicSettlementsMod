package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.engine.network.client.Client;
import net.bytebuddy.asm.Advice;
import opusliews.sleep.SleepSimulationSystem;
import opusliews.settlement.SettlementChestProtectionSystem;
import opusliews.settlement.SettlementPlayerBedSystem;

@DSMethodPatch(target = Client.class, name = "disconnect", arguments = {String.class})
public class SleepSimulationClientDisconnectPatch {
	@Advice.OnMethodEnter
	public static void onEnter() {
		SleepSimulationSystem.stopClient();
		SettlementChestProtectionSystem.clearClientState();
		SettlementPlayerBedSystem.clearClientState();
	}
}
