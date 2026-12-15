package opusliews.network;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;
import necesse.inventory.container.settlement.SettlementDependantContainer;
import necesse.level.maps.Level;
import necesse.level.maps.levelData.settlementData.ServerSettlementData;
import necesse.level.maps.levelData.settlementData.zones.SettlementWorkZone;
import opusliews.damage.WeatheringLevelData;
import opusliews.reinforcement.ReinforceZone;
import opusliews.zones.SettlementIndependentZoneSystem;

/** Client asks which tiles of a reinforce zone (on its current level) were already reinforced. */
public class PacketReinforceZoneStatusRequest extends Packet {
	private static final int maxSide = 256;
	private final int zoneUniqueID;
	private final Rectangle bounds;

	public PacketReinforceZoneStatusRequest(int zoneUniqueID, Rectangle bounds) {
		this.zoneUniqueID = zoneUniqueID;
		this.bounds = bounds;
		PacketWriter writer = new PacketWriter(this);
		writer.putNextInt(zoneUniqueID);
		writer.putNextInt(bounds.x);
		writer.putNextInt(bounds.y);
		writer.putNextShortUnsigned(Math.min(maxSide, bounds.width));
		writer.putNextShortUnsigned(Math.min(maxSide, bounds.height));
	}

	public PacketReinforceZoneStatusRequest(byte[] data) {
		super(data);
		PacketReader reader = new PacketReader(this);
		zoneUniqueID = reader.getNextInt();
		bounds = new Rectangle(reader.getNextInt(), reader.getNextInt(), reader.getNextShortUnsigned(), reader.getNextShortUnsigned());
	}

	@Override
	public void processServer(NetworkPacket packet, Server server, ServerClient client) {
		if (!(client.getContainer() instanceof SettlementDependantContainer)) return;
		ServerSettlementData settlement = ((SettlementDependantContainer)client.getContainer()).getServerData();
		if (settlement == null || !settlement.networkData.doesClientHaveAccess(client)) return;
		SettlementWorkZone zone = SettlementIndependentZoneSystem.getWorkZone(settlement, zoneUniqueID);
		if (!(zone instanceof ReinforceZone)) return;
		Level level = ((ReinforceZone)zone).getZoneLevel();
		if (level == null || client.getLevel() == null || !level.getIdentifier().equals(client.getLevel().getIdentifier())) return;
		WeatheringLevelData data = WeatheringLevelData.get(level, false);
		ArrayList<Point> points = new ArrayList<>();
		if (data != null) {
			for (int x = bounds.x; x < bounds.x + bounds.width; x++) {
				for (int y = bounds.y; y < bounds.y + bounds.height; y++) {
					if (zone.containsTile(x, y) && data.isZoneReinforcedAt(x, y)) points.add(new Point(x, y));
				}
			}
		}
		client.sendPacket(new PacketReinforceZoneStatus(zoneUniqueID, points));
	}
}
