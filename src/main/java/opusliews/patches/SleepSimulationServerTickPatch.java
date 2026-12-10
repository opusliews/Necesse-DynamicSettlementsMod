package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.engine.network.server.Server;
import net.bytebuddy.asm.Advice;
import opusliews.sleep.SleepSimulationSystem;

@DSMethodPatch(target = Server.class, name = "tick", arguments = {})
public class SleepSimulationServerTickPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This Server server) {
		SleepSimulationSystem.serverTick(server);
	}
}
