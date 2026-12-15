package opusliews.reinforcement;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import necesse.engine.GlobalData;
import necesse.engine.network.client.Client;
import necesse.engine.state.MainGame;
import necesse.engine.state.State;
import necesse.gfx.gameTexture.GameTexture;
import opusliews.network.PacketReinforceZoneStatusRequest;

/** Client side: which tiles of each reinforce zone were already reinforced (for the green OK marks). */
public final class ReinforceZoneClientCache {
	private static final long requestInterval = 1500L;
	private static final Map<Integer, List<Point>> reinforced = new HashMap<>();
	private static final Map<Integer, Long> lastRequest = new HashMap<>();
	private static GameTexture okTexture;

	private ReinforceZoneClientCache() {
	}

	public static synchronized void requestIfDue(int zoneUniqueID, Rectangle bounds) {
		long now = System.currentTimeMillis();
		Long last = lastRequest.get(zoneUniqueID);
		if (last != null && now - last < requestInterval) return;
		lastRequest.put(zoneUniqueID, now);
		Client client = getClient();
		if (client == null) return;
		client.network.sendPacket(new PacketReinforceZoneStatusRequest(zoneUniqueID, bounds));
	}

	public static synchronized void apply(int zoneUniqueID, List<Point> points) {
		reinforced.put(zoneUniqueID, Collections.unmodifiableList(new ArrayList<>(points)));
	}

	public static synchronized List<Point> getReinforced(int zoneUniqueID) {
		List<Point> points = reinforced.get(zoneUniqueID);
		return points == null ? Collections.emptyList() : points;
	}

	public static void drawOk(int drawX, int drawY) {
		if (okTexture == null) {
			try {
				okTexture = GameTexture.fromFile("ui/dsreinforcedok");
			} catch (RuntimeException e) {
				return;
			}
		}
		okTexture.initDraw().alpha(0.65F).draw(drawX + 8, drawY + 8);
	}

	private static Client getClient() {
		State state = GlobalData.getCurrentState();
		return state instanceof MainGame ? ((MainGame)state).getClient() : null;
	}
}
