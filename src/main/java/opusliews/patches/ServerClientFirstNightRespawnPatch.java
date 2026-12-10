package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.engine.network.server.ServerClient;
import net.bytebuddy.asm.Advice;
import opusliews.earlygame.FirstNightDeathSkipSystem;

@DSMethodPatch(target = ServerClient.class, name = "respawn", arguments = {})
public class ServerClientFirstNightRespawnPatch {
	@Advice.OnMethodEnter
	public static void onEnter(@Advice.This ServerClient client) {
		FirstNightDeathSkipSystem.onServerRespawn(client);
	}
}
