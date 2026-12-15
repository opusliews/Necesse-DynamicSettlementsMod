package opusliews.moddedweathering;

import necesse.engine.commands.CommandLog;
import necesse.engine.commands.ModularChatCommand;
import necesse.engine.commands.PermissionLevel;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;

/**
 * Opens the window to set how objects and floors from other mods weather. Server owner only.
 * Not a cheat: it does not ask for confirmation and does not affect achievements.
 */
public final class ModdedWeatheringCommand extends ModularChatCommand {
	public static final String commandName = "dsweathering";

	public ModdedWeatheringCommand() {
		super(commandName, "Set how objects and floors from other mods weather", PermissionLevel.OWNER, false);
	}

	@Override
	public void runModular(Client client, Server server, ServerClient serverClient, Object[] args, String[] errors, CommandLog logs) {
		if (serverClient == null) {
			logs.add("Run this in game as the server owner. The table is saved in " + ModdedWeathering.getFile());
			return;
		}
		serverClient.sendPacket(new PacketModdedWeatheringSync(ModdedWeathering.getEntries(), true));
	}
}
