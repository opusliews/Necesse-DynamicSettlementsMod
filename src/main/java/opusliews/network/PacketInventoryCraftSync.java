package opusliews.network;

import necesse.engine.network.NetworkPacket;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.client.Client;
import necesse.inventory.InventoryItem;
import opusliews.crafting.InventoryCraftingTime;

/**
 * Server to client: the authoritative inventory crafting progress and output slot contents.
 * The inventory crafting output lives in a mod-only inventory that Necesse doesn't sync itself.
 */
public class PacketInventoryCraftSync extends Packet {
	/** Encoded with ServerCraftTimer.encode; negative means no craft is running. */
	private final long timer;
	private final Packet outputContent;

	public PacketInventoryCraftSync(long timer, InventoryItem output) {
		this.timer = timer;
		this.outputContent = InventoryItem.getContentPacket(output);

		PacketWriter writer = new PacketWriter(this);
		writer.putNextLong(timer);
		writer.putNextContentPacket(outputContent);
	}

	public PacketInventoryCraftSync(byte[] data) {
		super(data);
		PacketReader reader = new PacketReader(this);
		timer = reader.getNextLong();
		outputContent = reader.getNextContentPacket();
	}

	@Override
	public void processClient(NetworkPacket packet, Client client) {
		InventoryCraftingTime.applyClientSync(client, timer, InventoryItem.fromContentPacket(outputContent));
	}
}
