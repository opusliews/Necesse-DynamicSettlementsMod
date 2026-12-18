package opusliews.burnlogs;

/** A work zone whose settlers burn logs, with its own choice of log types. */
public interface BurnLogFilterZone {
	BurnLogFilter getLogFilter();

	/** Sets the filter. The caller saves and sends the zone. */
	void setLogFilter(BurnLogFilter filter);
}
