package opusliews.network;

import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.server.Server;
import necesse.engine.network.server.ServerClient;
import necesse.inventory.container.ContainerAction;
import opusliews.crafting.InventoryCraftingTime;

/**
 * Client to server: a click on the inventory crafting output slot.
 * The game's own packet is applied to the open container, where the same slot index is e.g. a chest slot.
 */
public class PacketInventoryCraftOutputAction extends Packet {
	private final int actionID;
	private final int actionResult;

	public PacketInventoryCraftOutputAction(ContainerAction action, int actionResult) {
		this.actionID = action.getID();
		this.actionResult = actionResult;

		PacketWriter writer = new PacketWriter(this);
		writer.putNextByteUnsigned(actionID);
		writer.putNextInt(actionResult);
	}

	public PacketInventoryCraftOutputAction(byte[] data) {
		super(data);
		PacketReader reader = new PacketReader(this);
		actionID = reader.getNextByteUnsigned();
		actionResult = reader.getNextInt();
	}

	@Override
	public void processServer(NetworkPacket packet, Server server, ServerClient client) {
		if (actionID >= ContainerAction.values().length) return;
		InventoryCraftingTime.applyOutputAction(client, ContainerAction.getContainerAction(actionID), actionResult);
	}
}
