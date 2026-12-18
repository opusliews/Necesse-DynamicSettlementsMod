package opusliews;

import necesse.engine.GlobalData;
import necesse.engine.loading.ClientLoader;
import necesse.engine.commands.CommandsManager;
import necesse.engine.localization.message.LocalMessage;
import necesse.engine.modLoader.LoadedMod;
import necesse.engine.modLoader.ModListData;
import necesse.engine.modLoader.ModLoader;
import necesse.engine.modLoader.ModSettings;
import necesse.engine.modLoader.annotations.ModEntry;
import necesse.engine.network.PacketReader;
import necesse.engine.registries.*;
import necesse.engine.sound.gameSound.GameSound;
import necesse.engine.window.GameWindow;
import necesse.engine.window.WindowManager;
import necesse.entity.mobs.job.JobType;
import necesse.gfx.forms.components.localComponents.FormLocalLabel;
import necesse.gfx.forms.components.localComponents.FormLocalTextButton;
import necesse.gfx.forms.presets.ContinueForm;
import necesse.gfx.forms.presets.ModsForm;
import necesse.gfx.gameFont.FontOptions;
import necesse.gfx.gameTexture.GameTexture;
import necesse.inventory.item.Item;
import necesse.inventory.item.matItem.MatItem;
import necesse.inventory.item.toolItem.ToolType;
import necesse.level.gameObject.GameObject;
import necesse.level.maps.levelData.settlementData.notifications.SettlementNotificationRegistry;
import necesse.level.maps.levelData.settlementData.zones.SettlementWorkZoneRegistry;
import opusliews.blueprint.BlueprintAreaLevelData;
import opusliews.buff.*;
import opusliews.charcoal.CharcoalProductionBlockedNotification;
import opusliews.charcoal.CharcoalProductionZone;
import opusliews.clayfiring.ClayFiringSettingsLevelData;
import opusliews.clayfiring.ClayFiringAutomationLevelData;
import opusliews.clayfiring.ClayFiringBlockedNotification;
import opusliews.clayfiring.ClayFiringZone;
import opusliews.container.BlueprintWorkstationContainer;
import opusliews.commands.ListSettlementSettlersCommand;
import opusliews.commands.RepairCookingGuideCommand;
import opusliews.commands.SetSettlerHungerCommand;
import opusliews.container.CrudeWorkbenchContainer;
import opusliews.crafting.CraftingStationFeature;
import opusliews.crafting.CraftingTasksFeature;
import opusliews.crafting.JobRequestBulletinFeature;
import opusliews.damage.DamageRepairLevelData;
import opusliews.damage.WeatheringLevelData;
import opusliews.durability.ItemDurabilityRegistry;
import opusliews.earlygame.CrudeAnvilFeature;
import opusliews.earlygame.CrudeWorkbenchFeature;
import opusliews.earlygame.EarlyGameLevelData;
import opusliews.forms.BlueprintWorkstationContainerForm;
import opusliews.forms.CrudeWorkbenchContainerForm;
import opusliews.forge.ForgeCookingRecipeRegistry;
import opusliews.fishing.FishingAreaLevelData;
import opusliews.item.*;
import opusliews.jobs.CharcoalCleanupLevelJob;
import opusliews.jobs.CharcoalProductionLevelJob;
import opusliews.jobs.ClayFiringProductionLevelJob;
import opusliews.jobs.ClayFiringCleanupLevelJob;
import opusliews.jobs.ConstructionLevelJob;
import opusliews.jobs.RepairLevelJob;
import opusliews.logging.Logging;
import opusliews.mobs.BuilderHumanMob;
import opusliews.mobs.CarpenterHumanMob;
import opusliews.multilevelsettlement.SettlementLadderLevelData;
import opusliews.multilevelsettlement.SettlementCaveBedLevelData;
import opusliews.multilevelsettlement.SettlementLevelManagerLevelData;
import opusliews.multilevelsettlement.SettlementCaveBedSystem;
import opusliews.multilevelsettlement.SettlementLevelPreferenceSystem;
import opusliews.network.*;
import opusliews.object.*;
import opusliews.patching.PatchInstaller;
import opusliews.settler.JobRequestLevelData;
import opusliews.settler.BuilderSettler;
import opusliews.settler.CarpenterSettler;
import opusliews.sleep.SettlementSleepSettingsLevelData;
import opusliews.story.GuideStoryObjectiveRegistry;
import opusliews.tile.*;
import opusliews.torch.CrudeTorchLevelData;
import opusliews.worldgengating.WorldgenGatingLevelData;
import opusliews.zones.SettlementIndependentZonesLevelData;

import java.util.ArrayList;
import java.util.List;

@ModEntry
public class DynamicSettlements {
	public ModSettings initSettings() {
		// Necesse calls initSettings() before it would apply patches, so this is where the mod applies its own.
		// With Settlement Builders enabled the mod registers nothing and only shows the incompatibility notice,
		// so none of its patches may run: they expect its content (e.g. the recipe rework validates its items)
		// and would crash the game before the notice appears.
		if (!isSettlementBuildersEnabled()) {
			PatchInstaller.install();
		}
		return new DynamicSettlementsSettings();
	}

	private static boolean isSettlementBuildersEnabled() {
		return ModLoader.getEnabledMods().stream()
				.anyMatch(mod -> mod.id.equals("opusliews.settlementbuilders"));
	}

	public static int blueprintWorkstationContainerID;
	public static int crudeWorkbenchContainerID;
	public static boolean debugBlueprintMaterialGrant = false;
	public static boolean SBCompatFailure = false;
	public static GameSound stoneTapSound;
	public static GameSound clayDigSound;
	public static GameSound clayDigFastSound;
	public static GameSound rockSlideSound;
	public static GameTexture outlinedArrowTexture;

	public void preInit() {
		if (!isSettlementBuildersEnabled()) {
			return;
		}

		SBCompatFailure = true;
		setupIncompatibilityNotice();
	}

	private void setupIncompatibilityNotice() {
		ContinueForm form = new ContinueForm(
				"dynamicsettlementsincompatibility",
				520,
				300
		) {
			@Override
			public void onWindowResized(GameWindow window) {
				super.onWindowResized(window);
				setPosMiddle(window.getHudWidth() / 2, window.getHudHeight() / 2);
			}

			@Override
			public boolean canContinue() {
				return false;
			}
		};

		form.addComponent(new FormLocalLabel(
				new LocalMessage("ui", "modincompatibilitymessage"),
				new FontOptions(20),
				0,
				form.getWidth() / 2,
				20,
				form.getWidth() - 30
		));

		FormLocalTextButton disableSettlementBuilders = form.addComponent(
				new FormLocalTextButton(
						new LocalMessage("ui", "disablesettlementbuildersrestart"),
						20,
						175,
						form.getWidth() - 40
				)
		);

		disableSettlementBuilders.onClicked(event -> {
			disableModAndRestart("opusliews.settlementbuilders");
		});

		FormLocalTextButton disableDynamicSettlements = form.addComponent(
				new FormLocalTextButton(
						new LocalMessage("ui", "disabledynamicsettlementsrestart"),
						20,
						225,
						form.getWidth() - 40
				)
		);

		disableDynamicSettlements.onClicked(event -> {
			disableModAndRestart("opusliews.dynamicsettlements");
		});

		ClientLoader.loadingNoticeForms.add(form);
	}

	private void disableModAndRestart(String modID) {
		List<ModListData> modList = new ArrayList<>();

		for (LoadedMod mod : ModLoader.getAllMods()) {
			ModListData data = new ModListData(mod);

			if (mod.id.equals(modID)) {
				data.enabled = false;
			}

			modList.add(data);
		}

		ModLoader.saveModListSettings(modList);

		Runnable restart = ModsForm.restartGameRunnable();

		if (restart != null) {
			restart.run();
		} else {
			WindowManager.getWindow().requestClose();
		}
	}

	public void init() {
		if (SBCompatFailure) {
			return;
		}
		// Registrations
		CommandsManager.registerServerCommand(new ListSettlementSettlersCommand());
		CommandsManager.registerServerCommand(new SetSettlerHungerCommand());
		CommandsManager.registerServerCommand(new RepairCookingGuideCommand());
		opusliews.moddedweathering.ModdedWeathering.registerContent();

		BuffRegistry.registerBuff(MalignanceGogglesItem.buffStringID, new MalignanceGogglesBuff());
		BuffRegistry.registerBuff(TrapdoorHiddenBuff.stringID, new TrapdoorHiddenBuff());
		BuffRegistry.registerBuff(DeepHoleHiddenBuff.stringID, new DeepHoleHiddenBuff());
		BuffRegistry.registerBuff(RaidPreparingProtectionBuff.stringID, new RaidPreparingProtectionBuff());
		BuffRegistry.registerBuff(DeepHoleDiggingBuff.stringID, new DeepHoleDiggingBuff());
		BuffRegistry.registerBuff(DeepHoleCaveFallBuff.stringID, new DeepHoleCaveFallBuff());
		BuffRegistry.registerBuff(DeepHoleLadderDescentBuff.stringID, new DeepHoleLadderDescentBuff());
		BuffRegistry.registerBuff(HaulingHappinessSpeedBuff.stringID, new HaulingHappinessSpeedBuff());
		SettlerRegistry.registerSettler("builder", new BuilderSettler());
		SettlerRegistry.registerSettler("carpenter", new CarpenterSettler());
		SettlementCaveBedSystem.registerThought();
		SettlementLevelPreferenceSystem.registerThought();
		SettlementNotificationRegistry.registerNotification(CharcoalProductionBlockedNotification.stringID, new CharcoalProductionBlockedNotification());
		SettlementNotificationRegistry.registerNotification(ClayFiringBlockedNotification.stringID, new ClayFiringBlockedNotification());
		MobRegistry.registerMob("builderhuman",
				BuilderHumanMob.class, true);
		MobRegistry.registerMob("carpenterhuman",
				CarpenterHumanMob.class, true);

		CrudeWorkbenchFeature.register();
		CrudeAnvilFeature.register();
		DSItemRegistry.registerItems();
		opusliews.reinforcement.ReinforcementContent.registerItems();
		ItemDurabilityRegistry.registerDurability();
		ForgeCookingRecipeRegistry.registerRecipes();
		DSStoryObjectiveRegistry.registerObjectives();
		ItemRegistry.registerItem(DirtPileItem.stringID, new DirtPileItem(), 0.0F, true);
		ItemRegistry.registerItem("charcoal", new MatItem(500, Item.Rarity.NORMAL), 4.0F, true);
		ItemRegistry.registerItem(SharpenedStoneItem.stringID, new SharpenedStoneItem(), 0.5F, true);
		ItemRegistry.registerItem(FirestarterItem.stringID, new FirestarterItem(), 8.0F, true);
		ItemRegistry.registerItem(CrudeAxeItem.stringID, new CrudeAxeItem(), 6.0F, true);
		ItemRegistry.registerItem(CrudePickaxeItem.stringID, new CrudePickaxeItem(), 6.0F, true);
		TileRegistry.registerTile(ShallowHoleTile.stringID, new ShallowHoleTile(), 0.0F, false);
		TileRegistry.registerTile(DeepHoleTile.stringID, new DeepHoleTile(), 0.0F, false);
		for (int itemCount = 1; itemCount <= FiringPitTile.maxItems; itemCount++) {
			TileRegistry.registerTile(FiringPitTile.getStringID(itemCount), new FiringPitTile(itemCount), 0.0F, false);
		}
		TileRegistry.registerTile(FiringPitLogTile.stringID, new FiringPitLogTile(), 0.0F, false);
		TileRegistry.registerTile(BurningFiringPitTile.stringID, new BurningFiringPitTile(), 0.0F, false);
		TileRegistry.registerTile(CharcoalPitTile.stringID, new CharcoalPitTile(), 0.0F, false);
		TileRegistry.registerTile(CoveredCharcoalPitTile.stringID, new CoveredCharcoalPitTile(), 0.0F, false);
		TileRegistry.registerTile(BurningCharcoalPitTile.stringID, new BurningCharcoalPitTile(), 0.0F, false);
		TileRegistry.registerTile(ThinDirtTile.stringID, new ThinDirtTile(), 0.0F, false);

		ObjectRegistry.registerObject(StringWeavedSackObject.stringID, new StringWeavedSackObject(), 12.0F, true);
		ObjectRegistry.registerObject("blueprintworkstation",
				new BlueprintWorkstationObject(), 100.0F, true);
		ObjectRegistry.registerObject(
				JobRequestBulletinObject.stringID,
				new JobRequestBulletinObject(), 25.0F, true);
		ObjectRegistry.registerObject(
				WarningBellObject.stringID,
				new WarningBellObject(), 60.0F, true);
		CrudeTorchObject crudeTorchObject = new CrudeTorchObject();
		CrudeWallTorchObject crudeWallTorchObject = new CrudeWallTorchObject();
		crudeTorchObject.setWallPlaceObjectStringID(CrudeWallTorchObject.stringID);
		ObjectRegistry.registerObject(CrudeTorchObject.stringID, crudeTorchObject, 2.0F, true);
		ObjectRegistry.registerObject(CrudeWallTorchObject.stringID, crudeWallTorchObject, 0.0F, false);
		ObjectRegistry.registerObject(TrapdoorObject.openStringID, new TrapdoorObject(false), 20.0F, true);
		ObjectRegistry.registerObject(TrapdoorObject.closedStringID, new TrapdoorObject(true), 0.0F, false);
		ObjectRegistry.registerObject(HoleCaveLadderObject.stringID, new HoleCaveLadderObject(), 10.0F, true);
		ObjectRegistry.registerObject(HoleCaveLadderUpObject.stringID, new HoleCaveLadderUpObject(), 0.0F, false);
		ObjectRegistry.registerObject(DeepHoleCeilingLightObject.stringID, new DeepHoleCeilingLightObject(), 0.0F, false);
		opusliews.reinforcement.ReinforcementContent.registerTechsAndMills();
		PlacedLogRegistry.register();
		PlacedPlankRegistry.register();

		GameObject clayRock = ObjectRegistry.getObject("clayrock");
		clayRock.toolType = ToolType.SHOVEL;
		clayRock.toolTier = 0.0F;


		JobRequestBulletinFeature.register();

		crudeWorkbenchContainerID = ContainerRegistry.registerSettlementDependantLOContainer(
				(client, uniqueSeed, settlement, levelObject, content) -> new CrudeWorkbenchContainerForm(
						client,
						new CrudeWorkbenchContainer(client.getClient(), uniqueSeed, settlement, levelObject, new PacketReader(content))
				),
				(client, uniqueSeed, settlement, levelObject, content, serverObject) -> new CrudeWorkbenchContainer(
						client, uniqueSeed, settlement, levelObject, new PacketReader(content)
				)
		);

		blueprintWorkstationContainerID = ContainerRegistry.registerSettlementDependantOEContainer(
				(client, uniqueSeed, settlement, oe, content) -> new BlueprintWorkstationContainerForm(
						client,
						new BlueprintWorkstationContainer(
								client.getClient(),
								uniqueSeed,
								settlement,
								(BlueprintWorkstationObjectEntity)oe,
								new PacketReader(content)
						)
				),
				(client, uniqueSeed, settlement, oe, content, serverObject) -> new BlueprintWorkstationContainer(
						client,
						uniqueSeed,
						settlement,
						(BlueprintWorkstationObjectEntity)oe,
						new PacketReader(content)
				)
		);

		LevelDataRegistry.registerLevelData(BlueprintAreaLevelData.managerKey, BlueprintAreaLevelData.class);
		LevelDataRegistry.registerLevelData(DamageRepairLevelData.managerKey, DamageRepairLevelData.class);
		LevelDataRegistry.registerLevelData(WeatheringLevelData.managerKey, WeatheringLevelData.class);
		LevelDataRegistry.registerLevelData(JobRequestLevelData.managerKey, JobRequestLevelData.class);
		LevelDataRegistry.registerLevelData(SettlementSleepSettingsLevelData.managerKey, SettlementSleepSettingsLevelData.class);
		LevelDataRegistry.registerLevelData(CharcoalPitLevelData.managerKey, CharcoalPitLevelData.class);
		LevelDataRegistry.registerLevelData(ClayFiringSettingsLevelData.managerKey, ClayFiringSettingsLevelData.class);
		LevelDataRegistry.registerLevelData(ClayFiringAutomationLevelData.managerKey, ClayFiringAutomationLevelData.class);
		LevelDataRegistry.registerLevelData(EarlyGameLevelData.managerKey, EarlyGameLevelData.class);
		LevelDataRegistry.registerLevelData(CrudeTorchLevelData.managerKey, CrudeTorchLevelData.class);
		LevelDataRegistry.registerLevelData(WorldgenGatingLevelData.managerKey, WorldgenGatingLevelData.class);
		LevelDataRegistry.registerLevelData(SettlementLadderLevelData.managerKey, SettlementLadderLevelData.class);
		LevelDataRegistry.registerLevelData(SettlementCaveBedLevelData.managerKey, SettlementCaveBedLevelData.class);
		LevelDataRegistry.registerLevelData(SettlementLevelManagerLevelData.managerKey, SettlementLevelManagerLevelData.class);
		LevelDataRegistry.registerLevelData(FishingAreaLevelData.managerKey, FishingAreaLevelData.class);
		LevelDataRegistry.registerLevelData(SettlementIndependentZonesLevelData.managerKey, SettlementIndependentZonesLevelData.class);
		LevelDataRegistry.registerLevelData(DirtDensityLevelData.managerKey, DirtDensityLevelData.class);

		JobTypeRegistry.registerType(
				"construction",
				new JobType(
						true,
						true,
						new LocalMessage("jobs", "constructionname"),
						new LocalMessage("jobs", "constructiontip")
				)
		);

		JobTypeRegistry.registerType(
				"firing",
				new JobType(
						true,
						false,
						new LocalMessage("jobs", "firingname"),
						new LocalMessage("jobs", "firingtip")
				)
		);

		SettlementWorkZoneRegistry.registerZone(CharcoalProductionZone.stringID, CharcoalProductionZone.class);
		SettlementWorkZoneRegistry.registerZone(ClayFiringZone.stringID, ClayFiringZone.class);
		SettlementWorkZoneRegistry.registerZone(opusliews.reinforcement.ReinforceZone.stringID, opusliews.reinforcement.ReinforceZone.class);

		LevelJobRegistry.registerJob(
				CharcoalProductionZone.stringID,
				CharcoalProductionLevelJob.class,
				CharcoalProductionLevelJob::handler,
				"firing"
		);

		LevelJobRegistry.registerJob(
				"clayfiringproduction",
				ClayFiringProductionLevelJob.class,
				ClayFiringProductionLevelJob::handler,
				"firing"
		);

		LevelJobRegistry.registerJob(
				"clayfiringcleanup",
				ClayFiringCleanupLevelJob.class,
				ClayFiringCleanupLevelJob::handler,
				"firing"
		);

		LevelJobRegistry.registerJob(
				"charcoalcleanup",
				CharcoalCleanupLevelJob.class,
				CharcoalCleanupLevelJob::handler,
				"firing"
		);

		LevelJobRegistry.registerJob(
				"construction",
				ConstructionLevelJob.class,
				ConstructionLevelJob::handler,
				"construction"
		);

		LevelJobRegistry.registerJob(
				"reinforceconstruction",
				opusliews.jobs.ReinforceLevelJob.class,
				opusliews.jobs.ReinforceLevelJob::handler,
				"construction"
		);

		LevelJobRegistry.registerJob(
				"repair",
				RepairLevelJob.class,
				RepairLevelJob::handler,
				"construction"
		);

		PacketRegistry.registerPacket(PacketBlueprintUpdate.class);
		PacketRegistry.registerPacket(opusliews.network.PacketReinforceZoneStatusRequest.class);
		PacketRegistry.registerPacket(opusliews.network.PacketReinforceZoneStatus.class);
		PacketRegistry.registerPacket(opusliews.network.PacketReinforceZoneSetting.class);
		PacketRegistry.registerPacket(PacketPlaceBlueprintArea.class);
		PacketRegistry.registerPacket(PacketRequestBlueprintAreas.class);
		PacketRegistry.registerPacket(PacketSyncBlueprintAreas.class);
		PacketRegistry.registerPacket(PacketAddBlueprintArea.class);
		PacketRegistry.registerPacket(PacketRemoveBlueprintArea.class);
		PacketRegistry.registerPacket(PacketBuilderTilePlaceSound.class);
		PacketRegistry.registerPacket(PacketBuilderObjectPlaceSound.class);
		PacketRegistry.registerPacket(PacketEraseBlueprintProject.class);
		PacketRegistry.registerPacket(PacketBlueprintBlockedState.class);
		PacketRegistry.registerPacket(PacketBuilderRoadRepairToggle.class);
		PacketRegistry.registerPacket(PacketRequestInspectionGlassData.class);
		PacketRegistry.registerPacket(PacketInspectionGlassData.class);
		PacketRegistry.registerPacket(PacketWarningBellRing.class);
		PacketRegistry.registerPacket(PacketGuardDutyToggle.class);
		PacketRegistry.registerPacket(PacketGuardLevelAssignment.class);
		PacketRegistry.registerPacket(PacketGuardFatigueUpdate.class);
		PacketRegistry.registerPacket(PacketSettlementSleepSettingsRequest.class);
		PacketRegistry.registerPacket(PacketSettlementSleepSettingsSync.class);
		PacketRegistry.registerPacket(PacketSettlementSleepSettingsUpdate.class);
		PacketRegistry.registerPacket(PacketSettlementChestProtectionRequest.class);
		PacketRegistry.registerPacket(PacketSettlementChestProtectionSync.class);
		PacketRegistry.registerPacket(PacketSettlementChestProtectionUpdate.class);
		PacketRegistry.registerPacket(PacketPlayerSettlementBedAction.class);
		PacketRegistry.registerPacket(PacketPlayerSettlementBedRequest.class);
		PacketRegistry.registerPacket(PacketPlayerSettlementBedSync.class);
		PacketRegistry.registerPacket(PacketDigShallowHole.class);
		PacketRegistry.registerPacket(PacketDeepHoleInteract.class);
		PacketRegistry.registerPacket(PacketHoleCaveLadderInteract.class);
		PacketRegistry.registerPacket(PacketCharcoalPitInteract.class);
		PacketRegistry.registerPacket(PacketFirestarterUse.class);
		PacketRegistry.registerPacket(PacketPlaceLog.class);
		PacketRegistry.registerPacket(PacketPlacePlank.class);
		PacketRegistry.registerPacket(PacketCutPlacedPlank.class);
		PacketRegistry.registerPacket(PacketLogCutSound.class);
		PacketRegistry.registerPacket(PacketCharcoalProductionSettingsRequest.class);
		PacketRegistry.registerPacket(PacketCharcoalProductionSettingsUpdate.class);
		PacketRegistry.registerPacket(PacketCharcoalProductionSettingsSync.class);
		PacketRegistry.registerPacket(PacketClayFiringSettingsRequest.class);
		PacketRegistry.registerPacket(PacketClayFiringSettingsUpdate.class);
		PacketRegistry.registerPacket(PacketClayFiringSettingsSync.class);
		PacketRegistry.registerPacket(opusliews.network.PacketBurnLogFilterUpdate.class);
		PacketRegistry.registerPacket(PacketClayDiggingSound.class);
		PacketRegistry.registerPacket(PacketCrudeWorkbenchOutput.class);
		PacketRegistry.registerPacket(PacketCrudeAnvilOutput.class);
		PacketRegistry.registerPacket(PacketInventoryCraftSync.class);
		PacketRegistry.registerPacket(PacketCompleteGuideObjective.class);
		PacketRegistry.registerPacket(PacketCompleteJournalSection.class);
		PacketRegistry.registerPacket(PacketGuideJournalEvent.class);
		PacketRegistry.registerPacket(PacketEarlyProgressionSync.class);
		PacketRegistry.registerPacket(PacketSettlementStockRequest.class);
		PacketRegistry.registerPacket(PacketSettlementStockUpdate.class);
		PacketRegistry.registerPacket(PacketSettlementStockSync.class);
		PacketRegistry.registerPacket(PacketWorldgenGatingState.class);
		PacketRegistry.registerPacket(PacketWorldgenMimicGatingState.class);
		PacketRegistry.registerPacket(PacketRequestWorldgenGatingData.class);
		PacketRegistry.registerPacket(PacketSyncWorldgenGatingData.class);
		PacketRegistry.registerPacket(PacketToggleSettlementLadder.class);
		PacketRegistry.registerPacket(PacketSettlementLadderRequest.class);
		PacketRegistry.registerPacket(PacketSettlementLadderSync.class);
		PacketRegistry.registerPacket(PacketSettlementStorageRequest.class);
		PacketRegistry.registerPacket(PacketSettlementStorageSync.class);
		PacketRegistry.registerPacket(PacketToggleSettlementStorage.class);
		PacketRegistry.registerPacket(PacketOpenSettlementStorage.class);
		PacketRegistry.registerPacket(PacketSettlementWorkstationRequest.class);
		PacketRegistry.registerPacket(PacketSettlementWorkstationSync.class);
		PacketRegistry.registerPacket(PacketToggleSettlementWorkstation.class);
		PacketRegistry.registerPacket(PacketOpenSettlementWorkstation.class);
		PacketRegistry.registerPacket(PacketOpenMultiLevelSettlement.class);
		PacketRegistry.registerPacket(PacketSettlerLevelPreference.class);
		PacketRegistry.registerPacket(PacketSettlementBedLevelRequest.class);
		PacketRegistry.registerPacket(PacketSettlementBedLevelSync.class);
		PacketRegistry.registerPacket(PacketFishingAreasRequest.class);
		PacketRegistry.registerPacket(PacketFishingAreasSync.class);
		PacketRegistry.registerPacket(PacketFishingAreaAction.class);
		PacketRegistry.registerPacket(PacketSettlementIndependentZonesRequest.class);
		PacketRegistry.registerPacket(PacketSettlementIndependentZonesSync.class);
		PacketRegistry.registerPacket(PacketInventoryCraftOutputAction.class);

		CraftingStationFeature.register();
		CraftingTasksFeature.register();

		DSJournalEntryRegistry.registerEntries();
	}

	public void postInit() {
		if (SBCompatFailure) {
			return;
		}

		GuideStoryObjectiveRegistry.applyOrdering();
		GuideStoryObjectiveRegistry.moveObjectiveAfter("defeatevilsprotector", "guide27a");
		GuideStoryObjectiveRegistry.removeObjectivesFromOrdering(
				"gettingstarted",
				"equippingtrinket",
				"craftpickaxe",
				"gomining",
				"startsettlement",
				"exploringnecesse"
		);
		DSRecipeRegistry.registerRecipes();
		opusliews.reinforcement.ReinforcementContent.registerRecipes();
		makeGrassObjectsCompostable();
		// Sounds and textures come from client resources, which a dedicated server never loads.
		if (!GlobalData.isServer()) {
			loadSounds();

			outlinedArrowTexture = GameTexture.fromFile("ui/outlinedarrow");
		}

		// Loading allocates in a short burst, which makes the G1 collector reserve far more heap than the
		// game keeps using (~1.4 GB reserved vs ~250 MB live), and it does not shrink on its own. One
		// collection here lets it return that memory to the OS. Necesse launches with
		// -XX:+ExplicitGCInvokesConcurrent, so this runs concurrently instead of pausing the game.
		System.gc();
	}

	private static void makeGrassObjectsCompostable() {
		String[] grassObjectItemIDs = {
				"grass",
				"plainsgrass",
				"swampgrass",
				"deepswampgrass",
				"deepswamptallgrass",
				"witheredgrass",
				"cryptgrass"
		};

		for (String itemID : grassObjectItemIDs) {
			Item item = ItemRegistry.getItem(itemID);
			if (item == null) {
				Logging.logMessage("[Compost] Could not add grass object to compostables because item was not registered: " + itemID);
				continue;
			}
			item.addGlobalIngredient("anycompostable");
			Logging.logMessage("[Compost] Added grass object item to anycompostable: " + itemID);
		}
	}

	public static void loadSounds() {
		stoneTapSound = GameSound.fromFile("StoneTap");
		clayDigSound = GameSound.fromFile("ClayDig");
		clayDigFastSound = GameSound.fromFile("ClayDigFast");
		rockSlideSound = GameSound.fromFile("RockSlide");
	}
}
