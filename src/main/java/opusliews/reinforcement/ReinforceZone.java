package opusliews.reinforcement;

import java.awt.Color;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.Collection;
import java.util.List;
import java.util.function.BooleanSupplier;
import necesse.engine.gameLoop.tickManager.TickManager;
import necesse.engine.localization.message.GameMessage;
import necesse.engine.localization.message.LocalMessage;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.save.LoadData;
import necesse.engine.save.SaveData;
import necesse.engine.util.EventVariable;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.camera.GameCamera;
import necesse.gfx.drawables.SortedDrawable;
import necesse.gfx.forms.presets.containerComponent.settlement.SettlementAssignWorkForm;
import necesse.gfx.forms.presets.containerComponent.settlement.WorkZoneConfigComponent;
import necesse.level.maps.Level;
import necesse.level.maps.hudManager.HudDrawElement;
import necesse.level.maps.levelData.settlementData.storage.SettlementStorageItemIDIndex;
import necesse.level.maps.levelData.settlementData.zones.SettlementTileTickZone;
import necesse.level.maps.levelData.settlementData.zones.SettlementWorkZone;
import opusliews.damage.WeatheringLevelData;
import opusliews.jobs.ReinforceLevelJob;
import opusliews.zones.LevelScopedWorkZoneManager;

/**
 * "Reinforce Constructions" work zone. Builders apply reinforcement paste from settlement storage
 * to the blocks inside it, one tier at a time. Unless set to reinforce continuously, every block is
 * reinforced only once (until it is removed).
 */
public class ReinforceZone extends SettlementTileTickZone {
	public static final String stringID = "reinforceconstructions";
	public static final EventVariable<Boolean> hideZones = new EventVariable<>(false);

	private boolean continuous;

	public boolean isContinuous() {
		return continuous;
	}

	public void setContinuous(boolean continuous) {
		this.continuous = continuous;
	}

	public Level getZoneLevel() {
		if (manager instanceof LevelScopedWorkZoneManager) return ((LevelScopedWorkZoneManager)manager).level;
		return manager == null || manager.data == null ? null : manager.data.getLevel();
	}

	@Override
	protected void handleTile(Point tile) {
		Level level = getZoneLevel();
		if (level == null || !level.isServer()) return;
		if (level.jobsLayer.streamJobsInTile(tile.x, tile.y).anyMatch(job -> job instanceof ReinforceLevelJob)) return;
		WeatheringLevelData.ReinforceTarget target = findTarget(level, tile.x, tile.y);
		if (target == null) return;
		if (!hasPasteInStorage(target.getRequiredPasteTier())) return;
		level.jobsLayer.addJob(new ReinforceLevelJob(tile.x, tile.y, this, target.key, target.getRequiredPasteTier()));
	}

	/** The lowest-tier block at this tile this zone still wants to reinforce, or null. */
	public WeatheringLevelData.ReinforceTarget findTarget(Level level, int tileX, int tileY) {
		WeatheringLevelData data = WeatheringLevelData.get(level, false);
		if (data == null) return null;
		List<WeatheringLevelData.ReinforceTarget> targets = data.getReinforceTargetsAt(tileX, tileY);
		for (WeatheringLevelData.ReinforceTarget target : targets) {
			if (wants(target)) return target;
		}
		return null;
	}

	public boolean wants(WeatheringLevelData.ReinforceTarget target) {
		return target != null
				&& target.getRequiredPasteTier() >= 1
				&& target.getRequiredPasteTier() <= ReinforcementItemTier.maxTier
				&& (continuous || !target.zoneReinforced);
	}

	public boolean hasPasteInStorage(int pasteTier) {
		if (manager == null || manager.data == null) return false;
		SettlementStorageItemIDIndex index = manager.data.storageRecords.getIndex(SettlementStorageItemIDIndex.class);
		return index != null && index.getTotalItems(getPasteStringID(pasteTier)) > 0;
	}

	/** How many more blocks in this zone need the paste of this tier right now (capped). */
	public int countPendingTargets(int pasteTier, int cap) {
		Level level = getZoneLevel();
		WeatheringLevelData data = level == null ? null : WeatheringLevelData.get(level, false);
		if (data == null) return 0;
		int count = 0;
		for (Point point : zoning.getTiles()) {
			WeatheringLevelData.ReinforceTarget target = findTarget(level, point.x, point.y);
			if (target != null && target.getRequiredPasteTier() == pasteTier && ++count >= cap) break;
		}
		return count;
	}

	public static String getPasteStringID(int pasteTier) {
		return "reinforcementpaste" + pasteTier;
	}

	@Override
	public void addSaveData(SaveData save) {
		super.addSaveData(save);
		save.addBoolean("continuous", continuous);
	}

	@Override
	public void applySaveData(LoadData save, Collection<SettlementWorkZone> currentZones, int tileXOffset, int tileYOffset) {
		super.applySaveData(save, currentZones, tileXOffset, tileYOffset);
		continuous = save.getBoolean("continuous", false, false);
	}

	@Override
	public void writePacket(PacketWriter writer) {
		super.writePacket(writer);
		writer.putNextBoolean(continuous);
	}

	@Override
	public void applyPacket(PacketReader reader) {
		super.applyPacket(reader);
		continuous = reader.getNextBoolean();
	}

	@Override
	public WorkZoneConfigComponent getSettingsForm(SettlementAssignWorkForm<?> assignWork, Runnable backPressed, PacketReader reader) {
		return new ReinforceZoneConfigForm(assignWork, this, backPressed);
	}

	@Override
	public boolean isHiddenSetting() {
		return hideZones.get();
	}

	@Override
	protected GameMessage getDefaultName(int number) {
		return new LocalMessage("ui", "reinforcezonedefname", "number", number);
	}

	@Override
	public GameMessage getAbstractName() {
		return new LocalMessage("ui", "reinforcezone");
	}

	@Override
	public HudDrawElement getHudDrawElement(int drawPriority, BooleanSupplier overrideShow) {
		HudDrawElement zoneElement = getHudDrawElement(drawPriority, overrideShow, new Color(90, 200, 110, 150), new Color(40, 120, 60, 75));
		ReinforceZone zone = this;
		return new HudDrawElement() {
			@Override
			public void addDrawables(List<SortedDrawable> list, GameCamera camera, PlayerMob perspective) {
				zoneElement.addDrawables(list, camera, perspective);
				if (isHiddenSetting() && (overrideShow == null || !overrideShow.getAsBoolean())) return;
				Rectangle bounds = zone.getTileBounds();
				if (bounds == null) return;
				ReinforceZoneClientCache.requestIfDue(zone.getUniqueID(), bounds);
				List<Point> done = ReinforceZoneClientCache.getReinforced(zone.getUniqueID());
				if (done.isEmpty()) return;
				list.add(new SortedDrawable() {
					@Override
					public int getPriority() {
						return drawPriority + 1;
					}

					@Override
					public void draw(TickManager tickManager) {
						for (Point point : done) {
							if (!zone.containsTile(point.x, point.y)) continue;
							ReinforceZoneClientCache.drawOk(camera.getTileDrawX(point.x), camera.getTileDrawY(point.y));
						}
					}
				});
			}
		};
	}
}
