package opusliews.mill;

import necesse.engine.registries.RecipeTechRegistry;
import necesse.inventory.recipe.Ingredient;
import necesse.inventory.recipe.Tech;

import java.util.ArrayList;
import java.util.List;

/**
 * Mill tiers. Tier 0 is the vanilla grain mill (iron gears), which only grinds crops.
 * Every higher mill also does everything the lower mills do.
 */
public enum CrushingMillTier {
	GRAIN(0, "grainmill", "iron", null),
	DEMONIC(1, "demoniccrushingmill", "demonic", "demonicplate"),
	TUNGSTEN(2, "tungstencrushingmill", "tungsten", "tungstenplate"),
	ANCIENT_FOSSIL(3, "ancientfossilcrushingmill", "ancientfossil", "ancientfossilplate"),
	SPIDERITE(4, "spideritecrushingmill", "spiderite", "spideriteplate"),
	PEARLESCENT(5, "pearlescentcrushingmill", "pearlescent", "spideriteplate");

	public static final int gearsPerMill = 4;
	public static final int platesPerMill = 4;
	public static final int pearlescentDiamondsPerUpgrade = 8;
	public static final String pearlescentDiamondStringID = "pearlescentdiamond";

	public final int tier;
	public final String objectStringID;
	public final String gearMaterial;
	public final String plateStringID;
	/** Crushing tech this tier adds on top of the lower tiers. Null for the grain mill. */
	public Tech crushingTech;

	CrushingMillTier(int tier, String objectStringID, String gearMaterial, String plateStringID) {
		this.tier = tier;
		this.objectStringID = objectStringID;
		this.gearMaterial = gearMaterial;
		this.plateStringID = plateStringID;
	}

	public String getGearStringID() {
		return gearMaterial + "crushinggear";
	}

	public String getTechStringID() {
		return "dscrushing" + tier;
	}

	public boolean isVanilla() {
		return this == GRAIN;
	}

	public CrushingMillTier next() {
		int next = ordinal() + 1;
		return next < values().length ? values()[next] : null;
	}

	/** Every tech this mill can process: grain milling plus all crushing techs up to this tier. */
	public Tech[] getTechs() {
		List<Tech> techs = new ArrayList<>();
		techs.add(RecipeTechRegistry.GRAIN_MILL);
		for (CrushingMillTier other : values()) {
			if (other.tier <= tier && other.crushingTech != null) techs.add(other.crushingTech);
		}
		return techs.toArray(new Tech[0]);
	}

	/** Cost to upgrade a mill of the previous tier into this one. */
	public Ingredient[] getUpgradeCost() {
		if (this == PEARLESCENT) {
			return new Ingredient[]{new Ingredient(pearlescentDiamondStringID, pearlescentDiamondsPerUpgrade)};
		}
		if (plateStringID == null) return new Ingredient[0];
		return new Ingredient[]{
				new Ingredient(getGearStringID(), gearsPerMill),
				new Ingredient(plateStringID, platesPerMill)
		};
	}

	/** Parts that pop out of a mill of this tier when it is upgraded. */
	public List<Ingredient> getUpgradeRefund(CrushingMillTier upgradeTo) {
		List<Ingredient> refund = new ArrayList<>();
		if (upgradeTo == PEARLESCENT) {
			// The spiderite gears are set with diamonds in place and the spiderite plates stay as the body.
			return refund;
		}
		refund.add(new Ingredient(getGearStringID(), gearsPerMill));
		if (plateStringID != null) refund.add(new Ingredient(plateStringID, platesPerMill));
		return refund;
	}

	public static CrushingMillTier fromObjectStringID(String stringID) {
		if (stringID == null) return null;
		for (CrushingMillTier tier : values()) {
			if (tier.objectStringID.equals(stringID)) return tier;
		}
		return null;
	}
}
