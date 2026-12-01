package opusliews.crafting;

import necesse.inventory.container.Container;
import necesse.inventory.container.customAction.LongCustomAction;

/**
 * Timed-craft state for a crafting container, owned by the server.
 *
 * The server starts, completes and cancels crafts and mirrors every change to the client, which
 * only displays the progress bar. The client never runs its own timer, so client and server can
 * no longer disagree about whether a craft is running (which used to drop crafts or hide the
 * progress bar when their independent timers finished on different ticks).
 *
 * Must be constructed inside the container constructor, on both sides, in the same position
 * relative to other registered custom actions.
 */
public final class ServerCraftTimer {
	/** Client-side safety: stop showing a full bar if the server's stop message never arrives. */
	private static final long CLIENT_STALE_GRACE_MS = 3000L;
	private static final long STOPPED = -1L;

	private final Container container;
	private final LongCustomAction syncAction;

	private boolean active;
	private long startTime;
	private long durationMs = CraftingTime.DEFAULT_TIME_MS;

	public ServerCraftTimer(Container container) {
		this.container = container;
		this.syncAction = container.registerAction(new LongCustomAction() {
			@Override
			protected void run(long value) {
				if (ServerCraftTimer.this.container.client.isClient()) applyClientSync(value);
			}
		});
	}

	/** Server only: starts a craft and tells the client. */
	public void start(long durationMs) {
		if (!container.client.isServer()) return;
		this.active = true;
		this.startTime = System.currentTimeMillis();
		this.durationMs = Math.max(0L, durationMs);
		syncAction.runAndSend(encode(this.durationMs, 0L));
	}

	/** Server only: ends the current craft (completed or cancelled) and tells the client. */
	public void stop() {
		if (!container.client.isServer()) return;
		boolean wasActive = active;
		reset();
		if (wasActive) syncAction.runAndSend(STOPPED);
	}

	/** Clears local state without sending anything, e.g. when the container closes. */
	public void reset() {
		active = false;
		startTime = 0L;
		durationMs = CraftingTime.DEFAULT_TIME_MS;
	}

	/** Server only: true once the running craft has reached its duration. */
	public boolean isFinished() {
		return active && System.currentTimeMillis() - startTime >= durationMs;
	}

	/** True while a craft runs. On the client this mirrors the server. */
	public boolean isActive() {
		if (active && container.client.isClient()
				&& System.currentTimeMillis() - startTime >= durationMs + CLIENT_STALE_GRACE_MS) {
			active = false;
		}
		return active;
	}

	public float getProgress() {
		if (!isActive()) return 0.0F;
		if (durationMs <= 0L) return 1.0F;
		return Math.min(1.0F, (float)(System.currentTimeMillis() - startTime) / (float)durationMs);
	}

	private void applyClientSync(long value) {
		if (value < 0L) {
			reset();
			return;
		}
		long[] decoded = decode(value);
		active = true;
		durationMs = decoded[0];
		startTime = System.currentTimeMillis() - decoded[1];
	}

	/** Packs duration and elapsed time (both in ms) into one long; negative means stopped. */
	public static long encode(long durationMs, long elapsedMs) {
		long duration = Math.min(Math.max(durationMs, 0L), Integer.MAX_VALUE);
		long elapsed = Math.min(Math.max(elapsedMs, 0L), Integer.MAX_VALUE);
		return (duration << 32) | elapsed;
	}

	/** Returns {durationMs, elapsedMs} for a non-negative encoded value. */
	public static long[] decode(long value) {
		return new long[]{value >>> 32, value & 0xFFFFFFFFL};
	}
}
