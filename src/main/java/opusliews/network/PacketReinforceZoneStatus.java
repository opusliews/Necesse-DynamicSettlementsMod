package opusliews.network;

import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.client.Client;
import opusliews.reinforcement.ReinforceZoneClientCache;

public class PacketReinforceZoneStatus extends Packet {
	private final int zoneUniqueID;
	private final List<Point> points;

	public PacketReinforceZoneStatus(int zoneUniqueID, List<Point> points) {
		this.zoneUniqueID = zoneUniqueID;
		this.points = points;
		PacketWriter writer = new PacketWriter(this);
		writer.putNextInt(zoneUniqueID);
		writer.putNextInt(points.size());
		for (Point point : points) {
			writer.putNextInt(point.x);
			writer.putNextInt(point.y);
		}
	}

	public PacketReinforceZoneStatus(byte[] data) {
		super(data);
		PacketReader reader = new PacketReader(this);
		zoneUniqueID = reader.getNextInt();
		int size = Math.max(0, Math.min(65536, reader.getNextInt()));
		points = new ArrayList<>(size);
		for (int i = 0; i < size; i++) points.add(new Point(reader.getNextInt(), reader.getNextInt()));
	}

	@Override
	public void processClient(NetworkPacket packet, Client client) {
		ReinforceZoneClientCache.apply(zoneUniqueID, points);
	}
}
