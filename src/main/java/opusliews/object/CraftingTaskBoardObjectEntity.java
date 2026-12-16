package opusliews.object;

import necesse.engine.localization.Localization;
import java.awt.Point;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.packet.PacketObjectEntity;
import necesse.engine.save.LoadData;
import necesse.engine.save.SaveData;
import necesse.engine.world.worldData.SettlementsWorldData;
import necesse.entity.mobs.Mob;
import necesse.entity.objectEntity.ObjectEntity;
import necesse.level.maps.Level;
import opusliews.crafting.CraftingWorkSchedule;
import necesse.level.maps.LevelObject;
import necesse.level.maps.levelData.jobs.TileLevelJob;
import necesse.level.maps.levelData.settlementData.ServerSettlementData;
import opusliews.crafting.CraftingTaskLogic;
import opusliews.crafting.CraftingAutoStockSystem;
import opusliews.crafting.CraftingInputProtectionSystem;
import opusliews.crafting.CraftingStationLinkCache;
import opusliews.crafting.CraftingTaskRecipe;
import opusliews.crafting.SavedItemID;
import opusliews.forge.ForgeTaskSystem;
import opusliews.forge.ManaworksGeneratorFuelSystem;
import opusliews.forge.ForgeRequirementSystem;
import opusliews.forge.ForgeManualCleanupSystem;
import opusliews.crafting.CraftingTask;
import opusliews.jobs.CraftingStationLevelJob;
import opusliews.logging.Logging;
import opusliews.progression.GuideProgressionSystem;

public class CraftingTaskBoardObjectEntity extends ObjectEntity {
	public static final String TYPE = "craftingtaskboard";
	private static final long STATUS_REFRESH_MS = 1000L;

	private Point linkedStation;
	private final ArrayList<CraftingTask> tasks = new ArrayList<>();
	private final ArrayList<ForgeAssignment> forgeAssignments = new ArrayList<>();
	private int taskRevision;
	private long nextTaskID = 1L;

	private transient CraftingStationLevelJob craftingJob;
	private transient Integer assignedWorkerID;
	private transient int assignedDay = -1;
	private transient int nextTaskIndex;
	private transient long nextStatusRefreshTime;
	private transient long nextForgeFuelRefillTime;
	private transient long nextManaFuelRefillTime;
	private transient boolean linkCacheInitialized;
	private transient boolean linkValidationDirty;

	public CraftingTaskBoardObjectEntity(Level level, int tileX, int tileY) {
		super(level, TYPE, tileX, tileY);
	}

	@Override
	public void addSaveData(SaveData save) {

		super.addSaveData(save);
		if (linkedStation != null) {
			SaveData link = new SaveData("linkedStation");
			link.addInt("x", linkedStation.x);
			link.addInt("y", linkedStation.y);
			save.addSaveData(link);
		}

		SaveData tasksData = new SaveData("tasks");
		for (CraftingTask task : tasks) {
			SaveData taskData = new SaveData("task");
			task.addSaveData(taskData);
			tasksData.addSaveData(taskData);
		}
		save.addSaveData(tasksData);

		SaveData forgeAssignmentsData = new SaveData("forgeAssignments");
		for (ForgeAssignment assignment : forgeAssignments) {
			SaveData assignmentData = new SaveData("assignment");
			assignment.addSaveData(assignmentData);
			forgeAssignmentsData.addSaveData(assignmentData);
		}
		save.addSaveData(forgeAssignmentsData);

	}

	@Override
	public void applyLoadData(LoadData save) {

		super.applyLoadData(save);
		LoadData link = save.getFirstLoadDataByName("linkedStation");
		linkedStation = link == null ? null : new Point(link.getInt("x", 0), link.getInt("y", 0));

		tasks.clear();
		LoadData tasksData = save.getFirstLoadDataByName("tasks");
		if (tasksData != null) {
			for (LoadData taskData : tasksData.getLoadDataByName("task")) {
				CraftingTask task = new CraftingTask(taskData);
				if (task.itemID >= 0) {
					tasks.add(task);
				}
			}
		}
		ensureTaskIDs();
		forgeAssignments.clear();
		LoadData forgeAssignmentsData = save.getFirstLoadDataByName("forgeAssignments");
		if (forgeAssignmentsData != null) {
			for (LoadData assignmentData : forgeAssignmentsData.getLoadDataByName("assignment")) {
				forgeAssignments.add(new ForgeAssignment(assignmentData));
			}
		}
		nextStatusRefreshTime = 0L;
		linkCacheInitialized = false;
		linkValidationDirty = false;
		if (getLevel().isServer()) ForgeManualCleanupSystem.onBoardForgeAssignmentsChanged(this);

	}

	@Override
	public void setupContentPacket(PacketWriter writer) {

		super.setupContentPacket(writer);
		writer.putNextBoolean(linkedStation != null);
		if (linkedStation != null) {
			writer.putNextInt(linkedStation.x);
			writer.putNextInt(linkedStation.y);
		}

		writer.putNextInt(taskRevision);
		writer.putNextShortUnsigned(tasks.size());
		for (CraftingTask task : tasks) {
			task.writePacket(writer);
		}

	}

	@Override
	public void applyContentPacket(PacketReader reader) {

		super.applyContentPacket(reader);
		linkedStation = reader.getNextBoolean() ? new Point(reader.getNextInt(), reader.getNextInt()) : null;
		taskRevision = reader.getNextInt();
		tasks.clear();
		int count = reader.getNextShortUnsigned();
		for (int i = 0; i < count; i++) {
			tasks.add(new CraftingTask(reader));
		}

	}

	@Override
	public void serverTick() {

		super.serverTick();
		if (!linkCacheInitialized || linkValidationDirty) {
			validateLinkedStation();
			CraftingStationLinkCache.refreshBoard(this);
			linkCacheInitialized = true;
			linkValidationDirty = false;
		}
		processForgeAssignments();
		refillAssignedForgeFuel();
		refillManaworksGenerators();
		updateDailyAssignment();
		ensureCraftingJob();

		long now = getLevel().getTime();
		if (now >= nextStatusRefreshTime) {
			nextStatusRefreshTime = now + STATUS_REFRESH_MS;
			refreshTaskStatuses(false);
		}

	}

	@Override
	public void remove() {

		if (craftingJob != null) {
			craftingJob.remove();
			craftingJob = null;
		}
		releaseWorker();
		CraftingStationLinkCache.removeBoard(this);
		ForgeManualCleanupSystem.onBoardForgeAssignmentsChanged(this);
		super.remove();

	}

	public void onLinkedStationObjectChanged(int changedTileX, int changedTileY) {

		if (!getLevel().isServer() || linkedStation == null) return;
		if (linkedStation.x == changedTileX && linkedStation.y == changedTileY) {
			linkValidationDirty = true;
		}

	}

	private void validateLinkedStation() {

		if (linkedStation == null) return;

		ObjectEntity objectEntity = getLevel().entityManager.getObjectEntity(linkedStation.x, linkedStation.y);
		if (!(objectEntity instanceof DynamicCraftingStationObjectEntity)) {
			setLinkedStationInternal(null, true);
			return;
		}

		Point taskBoard = ((DynamicCraftingStationObjectEntity)objectEntity).getTaskBoard();
		if (taskBoard == null || taskBoard.x != tileX || taskBoard.y != tileY) {
			setLinkedStationInternal(null, true);
		}

	}

	private void updateDailyAssignment() {

		if (!getLevel().isServer()) {
			return;
		}

		int day = getLevel().getWorldEntity().getDay();
		// Release the worker once their resting time starts (night for most settlers,
		// day for nocturnal ones such as Insomniacs).
		if (assignedWorkerID != null && CraftingWorkSchedule.isResting(getLevel(), assignedWorkerID)) {
			releaseWorker();
			assignedDay = day;
			return;
		}

		if (assignedDay != -1 && assignedDay != day) {
			releaseWorker();
		}
		assignedDay = day;

		if (assignedWorkerID != null) {
			Mob mob = (Mob)getLevel().entityManager.mobs.get(assignedWorkerID, false);
			if (mob == null || mob.removed()) {
				releaseWorker();
			}
		}

	}

	private void ensureCraftingJob() {

		if (!getLevel().isServer()) return;

		DynamicCraftingStationObjectEntity stationEntity = getLinkedStationEntity();
		if (stationEntity == null || !stationEntity.supportsSettlerCraftingTasks()) {
			if (craftingJob != null) {
				craftingJob.remove();
				craftingJob = null;
			}
			releaseWorker();
			return;
		}

		if (linkedStation == null || tasks.isEmpty()) {
			if (craftingJob != null) {
				Logging.logMessage("[CraftingJob] Board " + tileX + "," + tileY
						+ " removing job: " + (linkedStation == null ? "no linked station" : "no tasks"));
				craftingJob.remove();
				craftingJob = null;
			}
			if (tasks.isEmpty()) releaseWorker();
			return;
		}

		if (craftingJob != null && !craftingJob.isRemoved()
				&& craftingJob.tileX == linkedStation.x && craftingJob.tileY == linkedStation.y) {
			return;
		}

		if (craftingJob != null) {
			Logging.logMessage("[CraftingJob] Board " + tileX + "," + tileY + " replacing stale/moved job");
			craftingJob.remove();
		}

		Logging.logMessage("[CraftingJob] Board " + tileX + "," + tileY + " adding job at station "
				+ linkedStation.x + "," + linkedStation.y + " tasks=" + tasks.size());
		CraftingStationLevelJob requested = new CraftingStationLevelJob(linkedStation.x, linkedStation.y, tileX, tileY);
		TileLevelJob added = getLevel().jobsLayer.addJob(requested, false, false);
		craftingJob = added instanceof CraftingStationLevelJob ? (CraftingStationLevelJob)added : null;
		Logging.logMessage("[CraftingJob] Board " + tileX + "," + tileY + " addJob result="
				+ (added == null ? "null" : added.getClass().getSimpleName())
				+ " valid=" + (craftingJob != null && craftingJob.isValid()));

	}

	public void addForgeAssignment(Point forgePoint, int outputItemID, int outputAmount, int inputSlot, String recipeKey) {

		if (forgePoint == null || outputItemID < 0 || outputAmount <= 0) return;
		forgeAssignments.add(new ForgeAssignment(forgePoint.x, forgePoint.y, outputItemID, outputAmount, inputSlot, recipeKey));
		ForgeManualCleanupSystem.onBoardForgeAssignmentsChanged(this);
		markDirty();

	}

	public boolean hasForgeAssignment(Point forgePoint) {

		if (forgePoint == null) return false;
		for (ForgeAssignment assignment : forgeAssignments) {
			if (assignment.forgeX == forgePoint.x && assignment.forgeY == forgePoint.y) return true;
		}
		return false;

	}

	/** -1: no assignment; -2: more than one; otherwise relative input slot. */
	public int getSingleForgeAssignmentSlot(Point point) {
		if (point == null) return -1;
		int found = -1;
		for (ForgeAssignment assignment : forgeAssignments) {
			if (assignment.forgeX != point.x || assignment.forgeY != point.y) continue;
			if (found != -1) return -2;
			found = assignment.inputSlot;
		}
		return found;
	}

	public int getForgeAssignmentOutput(Point point) {
		if (point == null) return -1;
		for (ForgeAssignment assignment : forgeAssignments) {
			if (assignment.forgeX == point.x && assignment.forgeY == point.y) return assignment.outputItemID;
		}
		return -1;
	}

	/** Output already queued in forges for this task's item and chosen recipe. */
	public int getPendingForgeAmount(CraftingTask task) {

		int total = 0;
		for (ForgeAssignment assignment : forgeAssignments) {
			if (assignment.isFor(task)) total += assignment.outputAmount;
		}
		return total;

	}

	private void refillManaworksGenerators() {
		if (!getLevel().isServer()) return;
		boolean needsForgeHeat = false;
		DynamicCraftingStationObjectEntity station = getLinkedStationEntity();
		if (station == null) return;
		for (CraftingTask task : tasks) {
			if (task.paused || task.amount <= 0) continue;
			if (task.sourceType == CraftingTask.SOURCE_FORGE) {
				needsForgeHeat = true;
				break;
			}
			CraftingTaskRecipe taskRecipe = CraftingTaskLogic.getTaskRecipe(this, task);
			if (taskRecipe != null && ForgeRequirementSystem.requiresRunningForge(station, taskRecipe.recipe)) {
				needsForgeHeat = true;
				break;
			}
		}
		// A linked mana Forge may also be needed for *manual* FRRs, which have
		// no task-board task at all. Keep its generator ready in that case.
		if (!needsForgeHeat) {
			boolean linkedManaForge = false;
			for (ObjectEntity forge : station.getValidLinkedForgeEntities()) {
				if (opusliews.forge.ForgeLinkCompatibility.isManaworks(forge)) {
					linkedManaForge = true;
					break;
				}
			}
			if (!linkedManaForge) return;
		}
		long now = getLevel().getTime();
		if (now < nextManaFuelRefillTime) return;
		nextManaFuelRefillTime = now + 3000L;
		ManaworksGeneratorFuelSystem.refill(this, CraftingTaskLogic.getStoragePool(this));
	}

	private void refillAssignedForgeFuel() {
		if (forgeAssignments.isEmpty()) return;
		long now = getLevel().getTime();
		if (now < nextForgeFuelRefillTime) return;
		nextForgeFuelRefillTime = now + 1000L;
		for (ForgeAssignment assignment : forgeAssignments) {
			ForgeTaskSystem.refillAssignedForgeFuel(this, new Point(assignment.forgeX, assignment.forgeY));
		}
	}

	private void processForgeAssignments() {

		if (!getLevel().isServer() || forgeAssignments.isEmpty()) return;
		boolean changed = false;
		for (int i = forgeAssignments.size() - 1; i >= 0; i--) {
			ForgeAssignment assignment = forgeAssignments.get(i);
			Point forgePoint = new Point(assignment.forgeX, assignment.forgeY);
			int collected = ForgeTaskSystem.collectAssignmentAmount(this, forgePoint, assignment.outputItemID,
					assignment.remainingOutputAmount);
			if (collected > 0) {
				assignment.remainingOutputAmount -= collected;
				changed = true;
				if (Logging.logEnabled) Logging.logMessage("[CraftingForgeJob] Partial output collected forge="
						+ assignment.forgeX + "," + assignment.forgeY + " output=" + assignment.outputItemID
						+ " collected=" + collected + " remaining=" + assignment.remainingOutputAmount);
			}
			if (assignment.remainingOutputAmount == 0) {
				ForgeTaskSystem.returnAssignmentInputs(this, forgePoint, assignment.inputSlot);
				forgeAssignments.remove(i);
				onForgeAssignmentCompleted(assignment);
				changed = true;
				continue;
			}
			if (!ForgeTaskSystem.isAssignmentStillProcessing(this, forgePoint)) {
				forgeAssignments.remove(i);
				Logging.logMessage("[CraftingForgeJob] Dropped interrupted forge assignment outputItem="
						+ assignment.outputItemID + " forge=" + assignment.forgeX + "," + assignment.forgeY);
				changed = true;
			}
		}
		if (changed) {
			ForgeManualCleanupSystem.onBoardForgeAssignmentsChanged(this);
			markDirty();
			nextStatusRefreshTime = 0L;
		}

	}

	private void onForgeAssignmentCompleted(ForgeAssignment assignment) {

		ServerSettlementData settlement = SettlementsWorldData.getSettlementsData(getLevel())
				.getServerDataAtTile(getLevel().getIdentifier(), tileX, tileY);
		if (settlement != null) GuideProgressionSystem.onAutomatedMetalworkingTaskFinished(settlement);
		for (int i = 0; i < tasks.size(); i++) {
			CraftingTask task = tasks.get(i);
			if (!assignment.isFor(task) || task.sourceType != CraftingTask.SOURCE_FORGE || task.paused || task.amount <= 0) continue;
			if (task.conditionType == CraftingTask.CONDITION_CRAFT_UNITS) {
				task.amount = Math.max(0, task.amount - assignment.outputAmount);
			}
			break;
		}

	}

	public Point getLinkedStation() {

		return linkedStation == null ? null : new Point(linkedStation);

	}

	public DynamicCraftingStationObjectEntity getLinkedStationEntity() {

		if (linkedStation == null) return null;
		ObjectEntity entity = getLevel().entityManager.getObjectEntity(linkedStation.x, linkedStation.y);
		if (!(entity instanceof DynamicCraftingStationObjectEntity)) return null;

		DynamicCraftingStationObjectEntity station = (DynamicCraftingStationObjectEntity)entity;
		Point board = station.getTaskBoard();
		if (board == null || board.x != tileX || board.y != tileY) return null;
		return station;

	}

	public LevelObject getValidLinkedStationObject() {

		DynamicCraftingStationObjectEntity station = getLinkedStationEntity();
		if (station == null) return null;

		int claimCount = 0;
		for (Object object : getLevel().entityManager.objectEntities) {
			if (!(object instanceof DynamicCraftingStationObjectEntity)) continue;
			Point board = ((DynamicCraftingStationObjectEntity)object).getTaskBoard();
			if (board != null && board.x == tileX && board.y == tileY) claimCount++;
		}
		return claimCount > 1 ? null : getLevel().getLevelObject(linkedStation.x, linkedStation.y);

	}

	public String getLinkedStationTextureKey() {

		DynamicCraftingStationObjectEntity station = getLinkedStationEntity();
		return station == null ? "unlinked" : station.getTaskBoardTextureKey();

	}

	public boolean supportsSettlerCraftingTasks() {

		DynamicCraftingStationObjectEntity station = getLinkedStationEntity();
		return station != null && station.supportsSettlerCraftingTasks();

	}

	public List<CraftingTask> getTasks() {

		ArrayList<CraftingTask> copy = new ArrayList<>();
		for (CraftingTask task : tasks) {
			copy.add(task.copy());
		}
		return copy;

	}

	public int getTaskCount() {

		return tasks.size();

	}

	public CraftingTask getTask(int index) {

		return index >= 0 && index < tasks.size() ? tasks.get(index) : null;

	}

	public int getTaskRevision() {

		return taskRevision;

	}

	private void ensureTaskIDs() {

		java.util.HashSet<Long> used = new java.util.HashSet<>();
		long highest = 0L;
		for (CraftingTask task : tasks) {
			if (task.taskID > 0L && used.add(task.taskID)) {
				highest = Math.max(highest, task.taskID);
			} else {
				task.taskID = 0L;
			}
		}
		nextTaskID = highest == Long.MAX_VALUE ? 1L : highest + 1L;
		for (CraftingTask task : tasks) {
			if (task.taskID == 0L) task.taskID = allocateTaskID(used);
		}

	}

	private long allocateTaskID() {

		java.util.HashSet<Long> used = new java.util.HashSet<>();
		for (CraftingTask task : tasks) if (task.taskID > 0L) used.add(task.taskID);
		return allocateTaskID(used);

	}

	private long allocateTaskID(java.util.Set<Long> used) {

		if (nextTaskID <= 0L) nextTaskID = 1L;
		while (used.contains(nextTaskID)) {
			nextTaskID++;
			if (nextTaskID <= 0L) nextTaskID = 1L;
		}
		long result = nextTaskID;
		used.add(result);
		nextTaskID++;
		if (nextTaskID <= 0L) nextTaskID = 1L;
		return result;

	}

	public boolean addTask(int expectedRevision, int itemID, int sourceType) {

		return addTask(expectedRevision, itemID, sourceType, "");

	}

	/** @param recipeKey the chosen recipe, {@link CraftingTaskRecipe#ANY_RECIPE_KEY}, or an empty string for the default one. */
	public boolean addTask(int expectedRevision, int itemID, int sourceType, String recipeKey) {

		if (expectedRevision != taskRevision) return false;
		refreshTaskStatusesNow();
		CraftingTask task = new CraftingTask(allocateTaskID(), itemID, sourceType, CraftingTask.CONDITION_CRAFT_UNITS, 0);
		task.recipeKey = recipeKey;
		tasks.add(task);
		commitTaskEdit();
		CraftingInputProtectionSystem.refreshBoardConfiguration(this);
		return true;

	}

	public boolean removeTask(int expectedRevision, int index) {

		if (expectedRevision != taskRevision || index < 0 || index >= tasks.size()) return false;
		tasks.remove(index);
		if (nextTaskIndex >= tasks.size()) nextTaskIndex = 0;
		commitTaskEdit();
		CraftingInputProtectionSystem.refreshBoardConfiguration(this);
		return true;

	}

	public boolean moveTask(int expectedRevision, int from, int to) {

		if (expectedRevision != taskRevision || from < 0 || from >= tasks.size() || to < 0 || to >= tasks.size() || from == to) {
			return false;
		}

		CraftingTask task = tasks.remove(from);
		tasks.add(to, task);
		commitTaskEdit();
		return true;

	}

	public boolean updateTask(int expectedRevision, int index, int conditionType, int amount) {

		if (expectedRevision != taskRevision) return false;
		refreshTaskStatusesNow();
		CraftingTask task = getTask(index);
		if (task == null) return false;

		task.conditionType = conditionType == CraftingTask.CONDITION_KEEP_STOCKED
				? CraftingTask.CONDITION_KEEP_STOCKED
				: CraftingTask.CONDITION_CRAFT_UNITS;
		task.amount = Math.max(0, Math.min(65535, amount));
		commitTaskEdit();
		return true;

	}

	public boolean setTaskPaused(int expectedRevision, int index, boolean paused) {

		if (expectedRevision != taskRevision) return false;
		refreshTaskStatusesNow();
		CraftingTask task = getTask(index);
		if (task == null || task.paused == paused) return false;
		task.paused = paused;
		commitTaskEdit();
		return true;

	}

	public boolean setTaskPriority(int expectedRevision, int index, boolean priority) {

		if (expectedRevision != taskRevision) {
			if (Logging.logEnabled) Logging.logMessage("[CraftingPriority] Toggle rejected: stale revision expected="
					+ expectedRevision + " actual=" + taskRevision + " index=" + index);
			return false;
		}
		CraftingTask task = getTask(index);
		if (task == null || task.priority == priority) return false;

		task.priority = priority;
		if (Logging.logEnabled) Logging.logMessage("[CraftingPriority] Board " + tileX + "," + tileY
				+ " taskID=" + task.taskID + " index=" + index + " priority=" + priority);
		commitTaskEdit();
		return true;

	}

	public void decrementCraftAmount(int index, int produced) {

		CraftingTask task = getTask(index);
		if (task == null || task.conditionType != CraftingTask.CONDITION_CRAFT_UNITS) return;
		task.amount = Math.max(0, task.amount - Math.max(0, produced));
		commitTaskEdit();

	}

	public void setLinkedStationInternal(Point point, boolean sync) {

		Point old = linkedStation == null ? null : new Point(linkedStation);
		linkedStation = point == null ? null : new Point(point);
		boolean changed = old == null ? linkedStation != null : !old.equals(linkedStation);
		if (changed) {
			releaseWorker();
			if (craftingJob != null) {
				craftingJob.remove();
				craftingJob = null;
			}
			if (getLevel().isServer()) {
				CraftingStationLinkCache.refreshBoard(this);
				if (linkedStation != null) pruneUnsupportedTasksAfterRelink();
			}
		}
		markDirty();
		nextStatusRefreshTime = 0L;
		if (sync) {
			syncContent();
		}

	}

	/** Retain tasks supported by the newly linked station, including shared recipes. */
	private void pruneUnsupportedTasksAfterRelink() {
		if (tasks.isEmpty()) return;
		// A transient/inconsistent link must not silently erase the player's task queue.
		if (getValidLinkedStationObject() == null) {
			if (Logging.logEnabled) Logging.logMessage("[CraftingTaskBoard] Relink task validation deferred: unresolved station board="
					+ tileX + "," + tileY + " station=" + linkedStation);
			return;
		}
		int removed = 0;
		for (int i = tasks.size() - 1; i >= 0; i--) {
			CraftingTask task = tasks.get(i);
			try {
				if (CraftingTaskLogic.getTaskRecipe(this, task) != null) continue;
			} catch (Exception error) {
				Logging.logMessage("[CraftingTaskBoard] Recipe validation failed; keeping task board="
						+ tileX + "," + tileY + " taskID=" + task.taskID + " error=" + error);
				continue;
			}
			if (Logging.logEnabled) Logging.logMessage("[CraftingTaskBoard] Removing unsupported task after station relink board="
					+ tileX + "," + tileY + " station=" + linkedStation + " taskID=" + task.taskID
					+ " itemID=" + task.itemID + " sourceType=" + task.sourceType);
			tasks.remove(i);
			removed++;
		}
		if (removed > 0) {
			if (nextTaskIndex >= tasks.size()) nextTaskIndex = 0;
			commitTaskEdit();
			CraftingInputProtectionSystem.refreshBoardConfiguration(this);
			if (Logging.logEnabled) Logging.logMessage("[CraftingTaskBoard] Relink pruning finished board="
					+ tileX + "," + tileY + " removed=" + removed + " remaining=" + tasks.size());
		}
	}

	private boolean isWorkerAssignedElsewhere(int uniqueID) {

		for (Object object : getLevel().entityManager.objectEntities) {
			if (object instanceof CraftingTaskBoardObjectEntity && object != this) {
				CraftingTaskBoardObjectEntity other = (CraftingTaskBoardObjectEntity)object;
				if (other.isAssignedTo(uniqueID)) {
					return true;
				}
			}
		}
		return false;

	}

	public boolean canBeClaimedBy(int uniqueID) {

		if (assignedWorkerID != null && assignedWorkerID != uniqueID) {
			return false;
		}
		return assignedWorkerID != null && assignedWorkerID == uniqueID || !isWorkerAssignedElsewhere(uniqueID);

	}

	public boolean claimWorker(int uniqueID) {

		if (CraftingWorkSchedule.isResting(getLevel(), uniqueID)) {
			return false;
		}
		if (!canBeClaimedBy(uniqueID)) {
			return false;
		}
		if (assignedWorkerID == null || assignedWorkerID == uniqueID) {
			assignedWorkerID = uniqueID;
			assignedDay = getLevel().getWorldEntity().getDay();
			return true;
		}
		return false;

	}

	public boolean isAssignedTo(int uniqueID) {

		return assignedWorkerID != null && assignedWorkerID == uniqueID;

	}

	public boolean isAssigned() {

		return assignedWorkerID != null;

	}

	public void releaseWorker() {

		assignedWorkerID = null;
		nextTaskIndex = 0;

	}

	/** Frees the board for any worker, but keeps the position in the task rotation. */
	public void pauseWorker() {

		assignedWorkerID = null;

	}

	public int getNextTaskIndex() {

		return nextTaskIndex;

	}

	public void advanceAfterTask(int index) {

		if (tasks.isEmpty()) {
			nextTaskIndex = 0;
			return;
		}

		CraftingTask task = getTask(index);
		if (task == null || !task.priority) {
			nextTaskIndex = (index + 1) % tasks.size();
		}

	}

	public boolean hasActionableTasksCached() {

		for (int i = 0; i < tasks.size(); i++) {
			if (isTaskActionableNow(i)) return true;
		}
		return false;

	}

	public boolean hasActionableTasks() {

		refreshTaskStatusesNow();
		for (int i = 0; i < tasks.size(); i++) {
			if (isTaskActionableNow(i)) return true;
		}
		return false;

	}

	public int findNextActionableTask() {

		refreshTaskStatusesNow();
		if (tasks.isEmpty()) return -1;

		// Priority tasks always pre-empt normal rotation and are evaluated in board
		// order. Starting from index 0 each time deliberately repeats the first
		// actionable priority task until it finishes or becomes blocked.
		for (int index = 0; index < tasks.size(); index++) {
			CraftingTask task = tasks.get(index);
			if (task.priority && isTaskActionableNow(index)) return index;
		}

		// With no actionable priority task, preserve the original round-robin
		// behavior for all non-priority tasks. Priority tasks are skipped here so
		// blocked/finished priority entries never disturb the normal task cursor.
		for (int offset = 0; offset < tasks.size(); offset++) {
			int index = (nextTaskIndex + offset) % tasks.size();
			CraftingTask task = tasks.get(index);
			if (!task.priority && isTaskActionableNow(index)) return index;
		}
		return -1;

	}

	private boolean isTaskActionableNow(int index) {

		CraftingTask task = getTask(index);
		if (task == null || task.status != CraftingTask.STATUS_IN_PROGRESS) return false;
		CraftingTaskRecipe taskRecipe = CraftingTaskLogic.getTaskRecipe(this, task);
		if (taskRecipe == null || !taskRecipe.isForgeRecipe()) return true;
		if (task.conditionType == CraftingTask.CONDITION_CRAFT_UNITS
				&& getPendingForgeAmount(task) >= task.amount) return false;
		return ForgeTaskSystem.getMissingIngredients(this, taskRecipe).isEmpty()
				&& ForgeTaskSystem.hasAvailableForge(this, taskRecipe)
				&& ForgeTaskSystem.hasFuelAvailable(this, taskRecipe)
				&& CraftingTaskLogic.canFitResult(this, taskRecipe);

	}

	public void refreshTaskStatusesNow() {

		refreshTaskStatuses(true);
		nextStatusRefreshTime = getLevel().getTime() + STATUS_REFRESH_MS;

	}

	private void refreshTaskStatuses(boolean syncImmediately) {

		if (!getLevel().isServer()) {
			return;
		}

		boolean changed = false;
		Point settlementPoint = linkedStation == null ? new Point(tileX, tileY) : linkedStation;
		ServerSettlementData settlement = SettlementsWorldData.getSettlementsData(getLevel())
				.getServerDataAtTile(getLevel().getIdentifier(), settlementPoint.x, settlementPoint.y);

		for (CraftingTask task : tasks) {
			int status;
			List<String> details = Collections.emptyList();

			if (task.paused) {
				status = CraftingTask.STATUS_PAUSED;
			} else if (task.amount <= 0) {
				status = CraftingTask.STATUS_FINISHED;
			} else if (getValidLinkedStationObject() == null) {
				status = CraftingTask.STATUS_PROBLEM;
				details = Collections.singletonList(Localization.translate("ui", "craftingboardinvalidstation"));
			} else if (task.conditionType == CraftingTask.CONDITION_KEEP_STOCKED
					&& CraftingTaskLogic.countSettlementStock(this, settlement, task.itemID) >= task.amount) {
				status = CraftingTask.STATUS_FINISHED;
			} else {
				CraftingTaskRecipe taskRecipe = CraftingTaskLogic.getTaskRecipe(this, task);
				if (taskRecipe == null) {
					status = CraftingTask.STATUS_PROBLEM;
					details = Collections.singletonList(Localization.translate("ui", "craftingrecipeunavailable"));
				} else {
					String stationProblem = taskRecipe.isForgeRecipe()
							? null
							: CraftingTaskLogic.getStationCraftingProblem(this, taskRecipe.recipe);
					if (stationProblem != null) {
						status = CraftingTask.STATUS_PROBLEM;
						details = Collections.singletonList(stationProblem);
					} else if (!taskRecipe.isForgeRecipe()
							&& ForgeRequirementSystem.requiresRunningForge(getLinkedStationEntity(), taskRecipe.recipe)
							&& ForgeRequirementSystem.getStatus(
									getLinkedStationEntity(),
									taskRecipe.recipe,
									CraftingTaskLogic.getStoragePool(this)
							) == ForgeRequirementSystem.Status.NO_LINKED_FORGE) {
						status = CraftingTask.STATUS_PROBLEM;
						details = Collections.singletonList(Localization.translate("ui", "craftingrequireslinkedforge"));
					} else if (!taskRecipe.isForgeRecipe()
							&& ForgeRequirementSystem.requiresRunningForge(getLinkedStationEntity(), taskRecipe.recipe)
							&& ForgeRequirementSystem.getStatus(
									getLinkedStationEntity(),
									taskRecipe.recipe,
									CraftingTaskLogic.getStoragePool(this)
							) == ForgeRequirementSystem.Status.NO_FUEL) {
						status = CraftingTask.STATUS_PROBLEM;
						details = Collections.singletonList(Localization.translate("ui", "statusmissingforgefuel"));
					} else if (taskRecipe.isForgeRecipe()
							&& (getLinkedStationEntity() == null || getLinkedStationEntity().getCompatibleLinkedForges().isEmpty())) {
						status = CraftingTask.STATUS_PROBLEM;
						details = Collections.singletonList(Localization.translate("ui", "craftingrequireslinkedforge"));
					} else {
						List<String> missing = CraftingTaskLogic.getMissingIngredients(this, taskRecipe);
						int pending = taskRecipe.isForgeRecipe() ? getPendingForgeAmount(task) : 0;
						boolean pendingCoversCraftUnits = task.conditionType == CraftingTask.CONDITION_CRAFT_UNITS
								&& pending >= task.amount;
						if (!pendingCoversCraftUnits && !missing.isEmpty()) {
							status = CraftingTask.STATUS_PROBLEM;
							if (missing.size() == 1 && missing.get(0).equals(Localization.translate("ui", "craftinginputnotlinked"))) {
								details = missing;
							} else {
								ArrayList<String> missingDetails = new ArrayList<>();
								missingDetails.add(task.usesAnyRecipe()
										? Localization.translate("ui", "craftingnoinputsforanyrecipe")
										: Localization.translate("ui", "craftingmissingingredientslist", "ingredients", String.join(", ", missing)));
								DynamicCraftingStationObjectEntity linkedStationEntity = getLinkedStationEntity();
								if (linkedStationEntity != null && linkedStationEntity.isAutoStockMissingIngredients()) {
									if (CraftingAutoStockSystem.isTaskDeliveryInProgress(this, task.taskID)) {
										missingDetails.add(Localization.translate("ui", "craftingdeliveryinprogress"));
									}
									if (CraftingAutoStockSystem.isInputCapacityBlocked(linkedStationEntity, task.taskID)) {
										missingDetails.add(Localization.translate("ui", "craftinginputfull"));
									}
								}
								details = missingDetails;
							}
						} else if (!pendingCoversCraftUnits && taskRecipe.isForgeRecipe()
								&& ForgeTaskSystem.hasAssignableForgeSlot(this, taskRecipe)
								&& !ForgeTaskSystem.hasFuelAvailable(this, taskRecipe)
								&& !ForgeTaskSystem.isManaPowerBlocked(this, taskRecipe)) {
							status = CraftingTask.STATUS_PROBLEM;
							details = Collections.singletonList(Localization.translate("ui", "statusmissingforgefuel"));
						} else if (taskRecipe.isForgeRecipe()
								&& ForgeTaskSystem.isManaPowerBlocked(this, taskRecipe)) {
							status = CraftingTask.STATUS_PROBLEM;
							details = Collections.singletonList(Localization.translate("ui", "statusmissingforgepower"));
						} else if (!pendingCoversCraftUnits && !CraftingTaskLogic.canFitResult(this, taskRecipe)) {
							status = CraftingTask.STATUS_PROBLEM;
							details = Collections.singletonList(
									CraftingTaskLogic.hasOutputStorage(this)
											? Localization.translate("ui", "craftingoutputfull")
											: Localization.translate("ui", "craftingoutputnotlinked")
							);
						} else {
							status = CraftingTask.STATUS_IN_PROGRESS;
						}
					}
				}
			}

			int previousStatus = task.status;
			if (task.setRuntimeStatus(status, details)) {
				changed = true;
				Logging.logMessage("[CraftingJob] Board " + tileX + "," + tileY + " task item=" + task.itemID
						+ " status " + previousStatus + " -> " + status
						+ (details.isEmpty() ? "" : " details=" + String.join(" | ", details)));
			}
		}

		boolean anyActionable = false;
		for (CraftingTask task : tasks) {
			if (task.status == CraftingTask.STATUS_IN_PROGRESS) {
				anyActionable = true;
				break;
			}
		}
		if (!anyActionable && assignedWorkerID != null) {
			releaseWorker();
		}

		if (changed) {
			markDirty();
			syncContent();
		}

	}

	private void commitTaskEdit() {

		taskRevision++;
		markDirty();
		nextStatusRefreshTime = 0L;
		refreshTaskStatuses(false);
		syncContent();

	}

	public void syncContentNow() {

		syncContent();

	}

	private void syncContent() {

		if (getLevel().isServer() && getLevel().getServer() != null) {
			getLevel().getServer().network.sendToClientsWithEntity(new PacketObjectEntity(this), this);
		}

	}
	private static final class ForgeAssignment {
		private final int forgeX;
		private final int forgeY;
		private final int outputItemID;
		private final int outputAmount;
		private int remainingOutputAmount;
		private final int inputSlot;
		private final String recipeKey;

		private ForgeAssignment(int forgeX, int forgeY, int outputItemID, int outputAmount, int inputSlot, String recipeKey) {
			this.forgeX = forgeX;
			this.forgeY = forgeY;
			this.outputItemID = outputItemID;
			this.outputAmount = Math.max(1, outputAmount);
			this.remainingOutputAmount = this.outputAmount;
			this.inputSlot = inputSlot;
			this.recipeKey = recipeKey;
		}

		private boolean isFor(CraftingTask task) {
			return outputItemID == task.itemID && recipeKey.equals(task.recipeKey);
		}

		private ForgeAssignment(LoadData data) {
			this(data.getInt("forgeX", 0), data.getInt("forgeY", 0),
					SavedItemID.load(data, "outputItemID", CraftingTask.SOURCE_FORGE, data.getSafeString("recipeKey", "", false)),
					data.getInt("outputAmount", 1), data.getInt("inputSlot", 0),
					data.getSafeString("recipeKey", "", false));
			this.remainingOutputAmount = Math.max(0, Math.min(outputAmount,
					data.getInt("remainingOutputAmount", outputAmount)));
		}

		private void addSaveData(SaveData data) {

			data.addInt("forgeX", forgeX);
			data.addInt("forgeY", forgeY);
			SavedItemID.save(data, "outputItemID", outputItemID);
			data.addInt("outputAmount", outputAmount);
			data.addInt("remainingOutputAmount", remainingOutputAmount);
			data.addInt("inputSlot", inputSlot);
			if (!recipeKey.isEmpty()) data.addSafeString("recipeKey", recipeKey);

		}
	}

}
