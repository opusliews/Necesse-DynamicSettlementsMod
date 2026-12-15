package opusliews.mill;

import java.awt.Color;
import necesse.engine.localization.Localization;
import necesse.engine.registries.ObjectRegistry;
import necesse.entity.mobs.PlayerMob;
import necesse.entity.objectEntity.ObjectEntity;
import necesse.gfx.gameTexture.GameTexture;
import necesse.gfx.gameTooltips.ListGameTooltips;
import necesse.inventory.InventoryItem;
import necesse.level.gameObject.container.GrainMillBaseObject;
import necesse.level.maps.Level;

/**
 * The four parts of a crushing mill. They reuse the vanilla grain mill's 2x2 layout, drawing and
 * settlement workstation behaviour; only textures, tooltips and the processing techs differ.
 */
public final class CrushingMillObjects {
	private CrushingMillObjects() {
	}

	public static void register(CrushingMillTier tier, Color mapColor) {
		Master o1 = new Master(tier, mapColor);
		int id1 = ObjectRegistry.registerObject(tier.objectStringID, o1, 40.0F * tier.tier, true);
		Part2 o2 = new Part2(tier, mapColor);
		int id2 = ObjectRegistry.registerObject(tier.objectStringID + "2", o2, 0.0F, false);
		Part3 o3 = new Part3(tier, mapColor);
		int id3 = ObjectRegistry.registerObject(tier.objectStringID + "3", o3, 0.0F, false);
		Part4 o4 = new Part4(tier, mapColor);
		int id4 = ObjectRegistry.registerObject(tier.objectStringID + "4", o4, 0.0F, false);
		o1.linkParts(id1, id2, id3, id4);
		o2.linkParts(id1, id2, id3, id4);
		o3.linkParts(id1, id2, id3, id4);
		o4.linkParts(id1, id2, id3, id4);
	}

	private static void applyCommon(GrainMillBaseObject object, CrushingMillTier tier, Color mapColor) {
		object.mapColor = mapColor;
		object.objectHealth = 100 + 50 * tier.tier;
	}

	private static void addTierTooltips(ListGameTooltips tooltips, CrushingMillTier tier) {
		tooltips.add(Localization.translate("itemtooltip", "dscrushingmilltip"));
		tooltips.add(Localization.translate("itemtooltip", "dscrushingmilltier" + tier.tier));
	}

	public static class Master extends GrainMillBaseObject.GrainMillObject {
		public final CrushingMillTier tier;

		public Master(CrushingMillTier tier, Color mapColor) {
			this.tier = tier;
			applyCommon(this, tier, mapColor);
		}

		public void linkParts(int id1, int id2, int id3, int id4) {
			this.setCounterIDs(id1, id2, id3, id4);
		}

		@Override
		public void loadTextures() {
			super.loadTextures();
			this.texture = GameTexture.fromFile("objects/" + tier.objectStringID);
			this.bladeTexture = GameTexture.fromFile("objects/" + tier.objectStringID + "blade");
		}

		@Override
		public ObjectEntity getNewObjectEntity(Level level, int x, int y) {
			return new CrushingMillObjectEntity(level, x, y, tier);
		}

		@Override
		public ListGameTooltips getItemTooltips(InventoryItem item, PlayerMob perspective) {
			ListGameTooltips tooltips = new ListGameTooltips();
			addTierTooltips(tooltips, tier);
			return tooltips;
		}
	}

	public static class Part2 extends GrainMillBaseObject.GrainMillObject2 {
		public Part2(CrushingMillTier tier, Color mapColor) {
			applyCommon(this, tier, mapColor);
		}

		public void linkParts(int id1, int id2, int id3, int id4) {
			this.setCounterIDs(id1, id2, id3, id4);
		}
	}

	public static class Part3 extends GrainMillBaseObject.GrainMillObject3 {
		public Part3(CrushingMillTier tier, Color mapColor) {
			applyCommon(this, tier, mapColor);
		}

		public void linkParts(int id1, int id2, int id3, int id4) {
			this.setCounterIDs(id1, id2, id3, id4);
		}
	}

	public static class Part4 extends GrainMillBaseObject.GrainMillObject4 {
		public Part4(CrushingMillTier tier, Color mapColor) {
			applyCommon(this, tier, mapColor);
		}

		public void linkParts(int id1, int id2, int id3, int id4) {
			this.setCounterIDs(id1, id2, id3, id4);
		}
	}
}
