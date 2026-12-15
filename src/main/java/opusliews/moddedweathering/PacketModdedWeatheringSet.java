package opusliews.moddedweathering;

import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;

/** Client to server: the server owner changed how one object or floor from another mod weathers. */
public class PacketModdedWeatheringSet extends Packet {
	private final String type;
	private final String id;
	private final int value;

	public PacketModdedWeatheringSet(String type, String id, int value) {
		this.type = type;
		this.id = id;
		this.value = value;

		PacketWriter writer = new PacketWriter(this);
		writer.putNextString(type);
		writer.putNextString(id);
		writer.putNextInt(value);
	}

	public PacketModdedWeatheringSet(byte[] data) {
		super(data);

		PacketReader reader = new PacketReader(this);
		type = reader.getNextString();
		id = reader.getNextString();
		value = reader.getNextInt();
	}

	@Override
	public void processServer(NetworkPacket packet, Server server, ServerClient client) {
		if (!ModdedWeathering.isOwner(client)) return;
		ModdedWeathering.applyOwnerChoice(server, type, id, value);
	}
}
