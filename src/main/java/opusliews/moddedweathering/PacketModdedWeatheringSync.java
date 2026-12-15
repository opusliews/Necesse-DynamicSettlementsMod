package opusliews.moddedweathering;

import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.client.Client;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Server to client: the whole table of objects and floors from other mods, optionally opening the window. */
public class PacketModdedWeatheringSync extends Packet {
	private final List<ModdedWeathering.Entry> entries;
	private final boolean openWindow;

	public PacketModdedWeatheringSync(Collection<ModdedWeathering.Entry> entries, boolean openWindow) {
		this.entries = new ArrayList<>(entries);
		this.openWindow = openWindow;

		PacketWriter writer = new PacketWriter(this);
		writer.putNextBoolean(openWindow);
		writer.putNextInt(this.entries.size());
		for (ModdedWeathering.Entry entry : this.entries) {
			writer.putNextString(entry.type);
			writer.putNextString(entry.id);
			writer.putNextString(entry.mod);
			writer.putNextInt(entry.tier);
			writer.putNextString(entry.source);
			writer.putNextInt(entry.autoTier);
			writer.putNextString(entry.autoSource);
		}
	}

	public PacketModdedWeatheringSync(byte[] data) {
		super(data);

		PacketReader reader = new PacketReader(this);
		openWindow = reader.getNextBoolean();
		int count = reader.getNextInt();
		entries = new ArrayList<>(count);
		for (int i = 0; i < count; i++) {
			String type = reader.getNextString();
			String id = reader.getNextString();
			String mod = reader.getNextString();
			int tier = reader.getNextInt();
			String source = reader.getNextString();
			int autoTier = reader.getNextInt();
			String autoSource = reader.getNextString();
			entries.add(new ModdedWeathering.Entry(type, id, mod, tier, source, autoTier, autoSource));
		}
	}

	@Override
	public void processClient(NetworkPacket packet, Client client) {
		ModdedWeathering.applyFromServer(entries);
		ModdedWeatheringForm.onTableUpdated(openWindow);
	}
}
