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
import opusliews.reinforcement.ReinforceZone;
import opusliews.zones.SettlementIndependentZoneActionSupport;
import opusliews.zones.SettlementIndependentZoneSystem;

/** Client sets "Reinforce Continuously" on a reinforce zone. */
public class PacketReinforceZoneSetting extends Packet {
	private final int zoneUniqueID;
	private final boolean continuous;

	public PacketReinforceZoneSetting(int zoneUniqueID, boolean continuous) {
		this.zoneUniqueID = zoneUniqueID;
		this.continuous = continuous;
		PacketWriter writer = new PacketWriter(this);
		writer.putNextInt(zoneUniqueID);
		writer.putNextBoolean(continuous);
	}

	public PacketReinforceZoneSetting(byte[] data) {
		super(data);
		PacketReader reader = new PacketReader(this);
		zoneUniqueID = reader.getNextInt();
		continuous = reader.getNextBoolean();
	}

	@Override
	public void processServer(NetworkPacket packet, Server server, ServerClient client) {
		if (!(client.getContainer() instanceof SettlementDependantContainer)) return;
		ServerSettlementData settlement = ((SettlementDependantContainer)client.getContainer()).getServerData();
		if (settlement == null || !settlement.networkData.doesClientHaveAccess(client)) return;
		SettlementWorkZone zone = SettlementIndependentZoneSystem.getWorkZone(settlement, zoneUniqueID);
		if (!(zone instanceof ReinforceZone)) return;
		((ReinforceZone)zone).setContinuous(continuous);
		LevelIdentifier owner = SettlementIndependentZoneSystem.getWorkZoneLevel(settlement, zoneUniqueID);
		if (owner != null) SettlementIndependentZoneSystem.persistWorkZone(settlement, owner, zone);
		SettlementIndependentZoneActionSupport.broadcastWork(settlement);
	}
}
