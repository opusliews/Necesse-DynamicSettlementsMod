package opusliews.reinforcement;

import java.awt.Color;
import necesse.engine.localization.message.LocalMessage;
import necesse.engine.network.PacketReader;
import necesse.engine.registries.ContainerRegistry;
import necesse.engine.registries.ItemRegistry;
import necesse.engine.registries.RecipeTechRegistry;
import necesse.entity.mobs.PlayerMob;
import necesse.entity.objectEntity.interfaces.OEInventory;
import necesse.inventory.container.object.OEInventoryContainer;
import necesse.inventory.container.settlement.events.SettlementDataEvent;
import necesse.inventory.item.Item;
import necesse.inventory.item.matItem.MatItem;
import necesse.inventory.recipe.Ingredient;
import necesse.inventory.recipe.Recipe;
import necesse.inventory.recipe.Recipes;
import necesse.inventory.recipe.Tech;
import necesse.level.gameObject.GameObject;
import necesse.level.maps.Level;
import opusliews.crafting.CraftingComponentCategories;
import opusliews.earlygame.CrudeWorkbenchFeature;
import opusliews.item.FireableMatItem;
import opusliews.item.MoldItem;
import opusliews.mill.CrushingMillContainer;
import opusliews.mill.CrushingMillContainerForm;
import opusliews.mill.CrushingMillObjects;
import opusliews.mill.CrushingMillTier;
import opusliews.mill.CrushingMillUpgrade;

/**
 * Items, mills and recipes of the reinforcement feature: crushing mills and gears, ground crops and
 * metals, reinforcement pastes, and crushed/refined ores.
 */
public final class ReinforcementContent {
	public static final String unfiredGearMoldStringID = "unfiredcrushinggearmold";
	public static final String gearMoldStringID = "crushinggearmold";
	public static final String pearlescentGearStringID = "pearlescentcrushinggear";

	/** Paste tier (1-4): the crop it is ground from, and the metal. Paste N raises a tier N-1 block to tier N. */
	public static final PasteDefinition[] pastes = new PasteDefinition[]{
			new PasteDefinition(1, "sunflower", "groundsunflower", "copperbar", "groundcopper", CrushingMillTier.DEMONIC),
			new PasteDefinition(2, "cactussapling", "groundcactus", "ironbar", "groundiron", CrushingMillTier.TUNGSTEN),
			new PasteDefinition(3, "rice", "groundrice", "glacialbar", "groundglacial", CrushingMillTier.ANCIENT_FOSSIL),
			new PasteDefinition(4, "caveglow", "groundcaveglow", "nightsteelbar", "groundnightsteel", CrushingMillTier.SPIDERITE)
	};

	/** Ores and the lowest mill that can crush them (gear metal must be stronger than the ore). */
	public static final OreDefinition[] ores = new OreDefinition[]{
			new OreDefinition("copper", 1.0F, CrushingMillTier.DEMONIC),
			new OreDefinition("iron", 1.5F, CrushingMillTier.DEMONIC),
			new OreDefinition("gold", 2.5F, CrushingMillTier.DEMONIC),
			new OreDefinition("ivy", 3.0F, CrushingMillTier.TUNGSTEN),
			new OreDefinition("tungsten", 6.0F, CrushingMillTier.ANCIENT_FOSSIL),
			new OreDefinition("glacial", 6.0F, CrushingMillTier.ANCIENT_FOSSIL),
			new OreDefinition("mycelium", 6.0F, CrushingMillTier.ANCIENT_FOSSIL),
			new OreDefinition("ancientfossil", 6.0F, CrushingMillTier.SPIDERITE),
			new OreDefinition("nightsteel", 8.0F, CrushingMillTier.SPIDERITE),
			new OreDefinition("spiderite", 10.0F, CrushingMillTier.PEARLESCENT)
	};

	/** Metal crushing gears cast in the gear mold: material, bar, ore (null if the metal has no ore). */
	public static final String[][] moldedGears = new String[][]{
			{"iron", "ironbar", "ironore"},
			{"demonic", "demonicbar", null},
			{"tungsten", "tungstenbar", "tungstenore"},
			{"ancientfossil", "ancientfossilbar", "ancientfossilore"},
			{"spiderite", "spideritebar", "spideriteore"}
	};

	public static final int gearBars = 8;
	public static final int barsPerOre = 4;
	public static final int crushedPerBar = 2;
	public static final int refinedPerBar = 1;

	public static int millContainerID = -1;

	private ReinforcementContent() {
	}

	// ---- init(): techs, objects, container, items ----

	public static void registerTechsAndMills() {
		for (CrushingMillTier tier : CrushingMillTier.values()) {
			if (tier.isVanilla()) continue;
			tier.crushingTech = RecipeTechRegistry.registerTech(
					tier.getTechStringID(), tier.objectStringID, new LocalMessage("object", tier.objectStringID));
		}

		CrushingMillObjects.register(CrushingMillTier.DEMONIC, new Color(86, 80, 111));
		CrushingMillObjects.register(CrushingMillTier.TUNGSTEN, new Color(98, 104, 113));
		CrushingMillObjects.register(CrushingMillTier.ANCIENT_FOSSIL, new Color(109, 68, 29));
		CrushingMillObjects.register(CrushingMillTier.SPIDERITE, new Color(81, 136, 34));
		CrushingMillObjects.register(CrushingMillTier.PEARLESCENT, new Color(184, 174, 255));

		millContainerID = ContainerRegistry.registerSettlementDependantOEContainer(
				(client, uniqueSeed, settlement, oe, content) -> new CrushingMillContainerForm(
						client,
						new CrushingMillContainer(client.getClient(), uniqueSeed, (SettlementDataEvent)settlement, (OEInventory)oe, new PacketReader(content))
				),
				(client, uniqueSeed, settlement, oe, content, serverObject) -> new CrushingMillContainer(
						client, uniqueSeed, (SettlementDataEvent)settlement, (OEInventory)oe, new PacketReader(content))
		);
	}

	/** Opens the mill container (with its upgrade button) instead of the vanilla processing one. */
	public static boolean handleMillInteract(GameObject object, Level level, int tileX, int tileY, PlayerMob player) {
		if (millContainerID == -1 || object == null || !object.isMultiTileMaster() || CrushingMillUpgrade.getTier(object) == null) {
			return false;
		}
		if (level.isServer() && player != null && player.isServerClient()) {
			OEInventoryContainer.openAndSendContainer(millContainerID, player.getServerClient(), level, tileX, tileY);
			opusliews.progression.GuideProgressionSystem.onMillOpened(player.getServerClient(), !CrushingMillUpgrade.getTier(object).isVanilla());
		}
		return true;
	}

	public static void registerItems() {
		for (PasteDefinition paste : pastes) {
			registerMaterial(paste.groundCropStringID, new MatItem(500, Item.Rarity.NORMAL), 1.0F + paste.tier, "ingredient", "organic", null);
			registerMaterial(paste.groundMetalStringID, new MatItem(500, Item.Rarity.NORMAL), 2.0F * paste.tier + 2.0F, "ingredient", "metal", null);
			registerMaterial(paste.getPasteStringID(), new ReinforcementPasteItem(paste.tier, paste.tier >= 3 ? Item.Rarity.UNCOMMON : Item.Rarity.NORMAL),
					3.0F * paste.tier + 2.0F, "ingredient", null, null);
		}

		registerMaterial(unfiredGearMoldStringID, new FireableMatItem(500, Item.Rarity.NORMAL, gearMoldStringID), 4.0F, null, null, null);
		registerMaterial(gearMoldStringID, new MoldItem(500, Item.Rarity.NORMAL), 6.0F, null, null, null);
		float[] gearValues = new float[]{48.0F, 80.0F, 160.0F, 160.0F, 224.0F};
		for (int i = 0; i < moldedGears.length; i++) {
			registerMaterial(moldedGears[i][0] + "crushinggear", new MatItem(100, Item.Rarity.NORMAL), gearValues[i], "mechanism", "metal", moldedGears[i][0]);
		}
		registerMaterial(pearlescentGearStringID, new MatItem(100, Item.Rarity.RARE), 400.0F, "mechanism", "gem", null);

		for (OreDefinition ore : ores) {
			// Crushed and refined ore sell for exactly what the raw ore sells for, so crushing or
			// refining never adds coin value by itself.
			registerMaterial(ore.getCrushedStringID(), new MatItem(500, Item.Rarity.NORMAL), ore.oreBrokerValue, "ingredient", "metal", ore.material);
			registerMaterial(ore.getRefinedStringID(), new MatItem(500, Item.Rarity.NORMAL), ore.oreBrokerValue, "ingredient", "metal", ore.material);
		}
	}

	private static void registerMaterial(String id, MatItem item, float brokerValue, String type, String materialClass, String material) {
		CraftingComponentCategories.categorize(item, type, materialClass, material);
		ItemRegistry.registerItem(id, item, brokerValue, true);
	}

	// ---- postInit(): recipes ----

	public static void registerRecipes() {
		// Gear mold, fired like the other clay molds.
		register(unfiredGearMoldStringID, 1, CrudeWorkbenchFeature.tech, new Ingredient("clay", 1));
		register(unfiredGearMoldStringID, 1, RecipeTechRegistry.WORKSTATION, new Ingredient("clay", 1));
		register(pearlescentGearStringID, 1, RecipeTechRegistry.FALLEN_ANVIL,
				new Ingredient("spideritecrushinggear", 1), new Ingredient(CrushingMillTier.pearlescentDiamondStringID, 2));

		// Mills from scratch. The vanilla grain mill recipe is in crafting_recipe_rework.tsv.
		registerMill(CrushingMillTier.DEMONIC, RecipeTechRegistry.DEMONIC_ANVIL);
		registerMill(CrushingMillTier.TUNGSTEN, RecipeTechRegistry.TUNGSTEN_ANVIL);
		registerMill(CrushingMillTier.ANCIENT_FOSSIL, RecipeTechRegistry.TUNGSTEN_ANVIL);
		registerMill(CrushingMillTier.SPIDERITE, RecipeTechRegistry.FALLEN_ANVIL);
		registerMill(CrushingMillTier.PEARLESCENT, RecipeTechRegistry.FALLEN_ANVIL);

		for (PasteDefinition paste : pastes) {
			// Crops grind in any mill (grain mill tech); the paste metal needs a mill with stronger gears.
			register(paste.groundCropStringID, 5, RecipeTechRegistry.GRAIN_MILL, new Ingredient(paste.cropStringID, 1));
			register(paste.groundMetalStringID, 2, paste.millTier.crushingTech, new Ingredient(paste.barStringID, 1));
			register(paste.getPasteStringID(), 4, RecipeTechRegistry.ALCHEMY,
					new Ingredient(paste.groundCropStringID, 1), new Ingredient(paste.groundMetalStringID, 2));
		}

		for (OreDefinition ore : ores) {
			register(ore.getCrushedStringID(), 1, ore.millTier.crushingTech, new Ingredient(ore.getOreStringID(), 1));
			register(ore.getRefinedStringID(), 1, RecipeTechRegistry.ALCHEMY, new Ingredient(ore.getCrushedStringID(), 1));
		}
	}

	private static void registerMill(CrushingMillTier tier, Tech tech) {
		register(tier.objectStringID, 1, tech,
				new Ingredient(tier.getGearStringID(), CrushingMillTier.gearsPerMill),
				new Ingredient(tier.plateStringID, CrushingMillTier.platesPerMill),
				new Ingredient("dsanyplank", 20),
				new Ingredient("wool", 10),
				new Ingredient("woodenshaft", 16));
	}

	private static void register(String result, int amount, Tech tech, Ingredient... ingredients) {
		Recipes.registerModRecipe(new Recipe(result, amount, tech, ingredients));
	}

	public static final class PasteDefinition {
		public final int tier;
		public final String cropStringID;
		public final String groundCropStringID;
		public final String barStringID;
		public final String groundMetalStringID;
		public final CrushingMillTier millTier;

		private PasteDefinition(int tier, String cropStringID, String groundCropStringID, String barStringID, String groundMetalStringID, CrushingMillTier millTier) {
			this.tier = tier;
			this.cropStringID = cropStringID;
			this.groundCropStringID = groundCropStringID;
			this.barStringID = barStringID;
			this.groundMetalStringID = groundMetalStringID;
			this.millTier = millTier;
		}

		public String getPasteStringID() {
			return "reinforcementpaste" + tier;
		}
	}

	public static final class OreDefinition {
		public final String material;
		/** Vanilla broker value of the raw ore. */
		public final float oreBrokerValue;
		public final CrushingMillTier millTier;

		private OreDefinition(String material, float oreBrokerValue, CrushingMillTier millTier) {
			this.material = material;
			this.oreBrokerValue = oreBrokerValue;
			this.millTier = millTier;
		}

		public String getOreStringID() {
			return material + "ore";
		}

		public String getBarStringID() {
			return material + "bar";
		}

		public String getCrushedStringID() {
			return "crushed" + material + "ore";
		}

		public String getRefinedStringID() {
			return "refinedcrushed" + material + "ore";
		}
	}
}
