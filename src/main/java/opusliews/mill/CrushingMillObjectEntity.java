package opusliews.mill;

import necesse.entity.objectEntity.GrainMillObjectEntity;
import necesse.level.maps.Level;

public class CrushingMillObjectEntity extends GrainMillObjectEntity {
	public final CrushingMillTier tier;

	public CrushingMillObjectEntity(Level level, int x, int y, CrushingMillTier tier) {
		super(level, x, y);
		this.tier = tier;
		this.techs = tier.getTechs();
	}
}
