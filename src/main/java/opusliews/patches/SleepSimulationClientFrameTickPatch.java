package opusliews.patches;

import necesse.engine.gameLoop.tickManager.TickManager;
import opusliews.patching.DSMethodPatch;
import necesse.engine.network.client.Client;
import net.bytebuddy.asm.Advice;
import opusliews.sleep.SleepSimulationSystem;

@DSMethodPatch(target = Client.class, name = "frameTick", arguments = {TickManager.class})
public class SleepSimulationClientFrameTickPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This Client client) {
		SleepSimulationSystem.clientFrameTick(client);
	}
}
