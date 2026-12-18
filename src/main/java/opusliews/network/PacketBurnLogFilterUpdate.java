package opusliews.network;

import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;
import necesse.engine.util.LevelIdentifier;
import necesse.inventory.container.settlement.SettlementDependantContainer;
import necesse.level.maps.levelData.settlementData.ServerSettlementData;
import necesse.level.maps.levelData.settlementData.zones.SettlementWorkZone;
import opusliews.burnlogs.BurnLogFilter;
import opusliews.burnlogs.BurnLogFilterZone;
import opusliews.zones.SettlementIndependentZoneActionSupport;
import opusliews.zones.SettlementIndependentZoneSystem;

/** Client sets which log types a charcoal or clay firing zone may burn. */
public class PacketBurnLogFilterUpdate extends Packet {
	private final int zoneUniqueID;
	private final BurnLogFilter filter;

	public PacketBurnLogFilterUpdate(int zoneUniqueID, BurnLogFilter filter) {
		this.zoneUniqueID = zoneUniqueID;
		this.filter = filter.copy();
		PacketWriter writer = new PacketWriter(this);
		writer.putNextInt(zoneUniqueID);
		this.filter.writePacket(writer);
	}

	public PacketBurnLogFilterUpdate(byte[] data) {
		super(data);
		PacketReader reader = new PacketReader(this);
		zoneUniqueID = reader.getNextInt();
		filter = BurnLogFilter.readPacket(reader);
	}

	@Override
	public void processServer(NetworkPacket packet, Server server, ServerClient client) {
		if (!(client.getContainer() instanceof SettlementDependantContainer)) return;
		ServerSettlementData settlement = ((SettlementDependantContainer)client.getContainer()).getServerData();
		if (settlement == null || !settlement.networkData.doesClientHaveAccess(client)) return;
		SettlementWorkZone zone = SettlementIndependentZoneSystem.getWorkZone(settlement, zoneUniqueID);
		if (!(zone instanceof BurnLogFilterZone)) return;
		((BurnLogFilterZone)zone).setLogFilter(filter);
		LevelIdentifier owner = SettlementIndependentZoneSystem.getWorkZoneLevel(settlement, zoneUniqueID);
		if (owner != null) SettlementIndependentZoneSystem.persistWorkZone(settlement, owner, zone);
		SettlementIndependentZoneActionSupport.broadcastWork(settlement);
	}
}
