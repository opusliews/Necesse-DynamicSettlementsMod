package opusliews.jobs;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.ListIterator;
import necesse.engine.localization.message.LocalMessage;
import necesse.engine.registries.ItemRegistry;
import necesse.engine.save.LoadData;
import necesse.entity.mobs.job.EntityJobWorker;
import necesse.entity.mobs.job.FoundJob;
import necesse.entity.mobs.job.JobSequence;
import necesse.entity.mobs.job.JobTypeHandler;
import necesse.entity.mobs.job.LinkedListJobSequence;
import necesse.entity.mobs.job.activeJob.ActiveJob;
import necesse.entity.mobs.job.activeJob.ActiveJobResult;
import necesse.entity.mobs.job.activeJob.PickupSettlementStorageActiveJob;
import necesse.entity.mobs.job.activeJob.PerformLevelJobEventActiveJob;
import necesse.entity.mobs.job.activeJob.TileActiveJob;
import necesse.inventory.InventoryItem;
import necesse.level.maps.levelData.jobs.HasStorageLevelJob;
import necesse.level.maps.levelData.jobs.JobMoveToTile;
import necesse.level.maps.levelData.jobs.TileLevelJob;
import necesse.level.maps.levelData.settlementData.SettlementStoragePickupSlot;
import necesse.level.maps.levelData.settlementData.storage.SettlementStorageItemIDIndex;
import necesse.level.maps.levelData.settlementData.storage.SettlementStorageRecords;
import opusliews.damage.WeatheringLevelData;
import opusliews.logging.Logging;
import opusliews.mobs.BuilderHumanMob;
import opusliews.network.PacketBuilderObjectPlaceSound;
import opusliews.reinforcement.ReinforceZone;

/**
 * A builder takes reinforcement paste from settlement storage and applies it to one block inside a
 * Reinforce Constructions zone, raising its weathering tier by one. Never posts notifications.
 */
public class ReinforceLevelJob extends TileLevelJob {
	/** Most paste a builder takes in one trip; leftovers are used on the next blocks. */
	public static final int maxPasteCarried = 8;
	private static final int animationTime = 1000;

	private final ReinforceZone zone;
	private final String targetKey;
	private final int pasteTier;
	private long nextActionTime;

	public ReinforceLevelJob(int tileX, int tileY, ReinforceZone zone, String targetKey, int pasteTier) {
		super(tileX, tileY);
		this.zone = zone;
		this.targetKey = targetKey;
		this.pasteTier = pasteTier;
	}

	public ReinforceLevelJob(LoadData save) {
		super(save);
		this.zone = null;
		this.targetKey = null;
		this.pasteTier = 0;
	}

	@Override
	public boolean shouldSave() {
		return false;
	}

	public String getPasteStringID() {
		return ReinforceZone.getPasteStringID(pasteTier);
	}

	@Override
	public boolean isValid() {
		if (!super.isValid() || zone == null || zone.isRemoved() || !zone.containsTile(tileX, tileY)) return false;
		WeatheringLevelData data = WeatheringLevelData.get(getLevel(), false);
		if (data == null) return false;
		WeatheringLevelData.ReinforceTarget target = data.getReinforceTarget(targetKey);
		return target != null && zone.wants(target) && target.getRequiredPasteTier() == pasteTier;
	}

	private static int countCarried(EntityJobWorker worker, String stringID) {
		int count = 0;
		for (InventoryItem item : worker.getWorkInventory().items()) {
			if (item != null && item.item.getStringID().equals(stringID)) count += item.getAmount();
		}
		return count;
	}

	private static boolean consumeCarried(EntityJobWorker worker, String stringID) {
		ListIterator<InventoryItem> iterator = worker.getWorkInventory().listIterator();
		while (iterator.hasNext()) {
			InventoryItem item = iterator.next();
			if (item == null || !item.item.getStringID().equals(stringID)) continue;
			if (item.getAmount() <= 1) iterator.remove();
			else item.setAmount(item.getAmount() - 1);
			worker.getWorkInventory().markDirty();
			return true;
		}
		return false;
	}

	private TileActiveJob getActiveJob(EntityJobWorker worker, JobTypeHandler.TypePriority priority) {
		return new TileActiveJob(worker, priority, tileX, tileY) {
			private boolean started;
			private long nextAnimationTime;

			@Override
			public JobMoveToTile getMoveToTile(JobMoveToTile lastTile) {
				return new JobMoveToTile(tileX, tileY, true);
			}

			@Override
			public void tick(boolean isCurrent, boolean isMovingTo) {
				ReinforceLevelJob.this.reservable.reserve(worker.getMobWorker());
			}

			@Override
			public boolean isValid(boolean isCurrent) {
				return !ReinforceLevelJob.this.isRemoved()
						&& ReinforceLevelJob.this.isValid()
						&& ReinforceLevelJob.this.reservable.isAvailable(worker.getMobWorker());
			}

			@Override
			public ActiveJobResult perform() {
				BuilderHumanMob builder = (BuilderHumanMob)worker.getMobWorker();
				long currentTime = getLevel().getTime();
				if (!started) {
					started = true;
					nextActionTime = currentTime + builder.getWorkActionDelay();
				}
				if (currentTime < nextActionTime) {
					// Start a new swing only after the previous one has finished, never every tick.
					if (currentTime >= nextAnimationTime) {
						nextAnimationTime = currentTime + animationTime;
						worker.showWorkAnimation(tileX * 32 + 16, tileY * 32 + 16, ItemRegistry.getItem(getPasteStringID()), animationTime, true);
					}
					return ActiveJobResult.PERFORMING;
				}
				if (!ReinforceLevelJob.this.isValid()) return ActiveJobResult.FAILED;
				if (!consumeCarried(worker, getPasteStringID())) return ActiveJobResult.FAILED;

				WeatheringLevelData data = WeatheringLevelData.get(getLevel(), false);
				if (data == null || !data.applyReinforcement(targetKey)) {
					worker.getWorkInventory().add(new InventoryItem(getPasteStringID(), 1));
					return ActiveJobResult.FAILED;
				}
				getLevel().getServer().network.sendToClientsWithTile(new PacketBuilderObjectPlaceSound(tileX, tileY), getLevel(), tileX, tileY);
				opusliews.progression.GuideProgressionSystem.onReinforcementApplied(builder.getSettlerSettlementServerData());
				if (Logging.logEnabled) {
					Logging.logMessage("[Reinforce] Builder " + builder.getUniqueID() + " applied " + getPasteStringID()
							+ " to " + targetKey + " at " + tileX + ", " + tileY);
				}
				return ActiveJobResult.FINISHED;
			}
		};
	}

	public static JobSequence getJobSequence(BuilderHumanMob worker, FoundJob<ReinforceLevelJob> foundJob) {
		ReinforceLevelJob job = foundJob.job;
		if (!job.isValid()) return null;
		String pasteStringID = job.getPasteStringID();
		List<ActiveJob> jobs = new ArrayList<>();

		// Put away anything else the builder is carrying. Other paste tiers are kept for the next
		// blocks, so a builder never shuttles paste back and forth between storage and the zone.
		for (InventoryItem item : worker.getWorkInventory().items()) {
			if (item == null || item.item.getStringID().startsWith("reinforcementpaste")) continue;
			ArrayList<HasStorageLevelJob.DropOffFind> locations = HasStorageLevelJob.findDropOffLocation(worker, item);
			int capacity = 0;
			for (HasStorageLevelJob.DropOffFind location : locations) capacity += location.item.getAmount();
			if (capacity < item.getAmount()) {
				cancel(jobs);
				return null;
			}
			for (HasStorageLevelJob.DropOffFind location : locations) jobs.add(location.getActiveJob(worker, foundJob.priority, null, false));
		}

		if (countCarried(worker, pasteStringID) <= 0) {
			SettlementStorageRecords records = PickupSettlementStorageActiveJob.getStorageRecords(worker);
			if (records == null) {
				cancel(jobs);
				return null;
			}
			SettlementStorageItemIDIndex index = records.getIndex(SettlementStorageItemIDIndex.class);
			int wanted = Math.max(1, job.zone.countPendingTargets(job.pasteTier, maxPasteCarried));
			LinkedList<SettlementStoragePickupSlot> slots = index == null ? null : index.findPickupSlots(pasteStringID, worker, null, 1, wanted);
			if (slots == null || slots.isEmpty()) {
				cancel(jobs);
				return null;
			}
			for (SettlementStoragePickupSlot slot : slots) jobs.add(slot.toPickupJob(worker, foundJob.priority));
		}

		LinkedListJobSequence sequence = new LinkedListJobSequence(new LocalMessage("activities", "reinforcing"), false);
		sequence.addAll(jobs);
		sequence.add(job.getActiveJob(worker, foundJob.priority));
		sequence.add(new PerformLevelJobEventActiveJob(worker, foundJob));
		return sequence;
	}

	private static void cancel(List<ActiveJob> jobs) {
		for (ActiveJob job : jobs) job.onCancelled(true, false, false);
		jobs.clear();
	}

	public static JobTypeHandler.SubHandler<ReinforceLevelJob> handler(EntityJobWorker worker, JobTypeHandler handler) {
		if (!(worker instanceof BuilderHumanMob)) return null;
		BuilderHumanMob builder = (BuilderHumanMob)worker;
		return handler
				.setJobHandler(ReinforceLevelJob.class, foundJob -> getJobSequence(builder, (FoundJob<ReinforceLevelJob>)foundJob))
				.setPredicate(() -> !builder.isOnStrike()
						&& !builder.hasCompletedMission()
						&& builder.isSettler()
						&& builder.isSettlerWithinSettlement()
						&& !builder.adventureParty.isInAdventureParty());
	}
}
