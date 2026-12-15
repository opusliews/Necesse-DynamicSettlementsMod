package opusliews.container;

import necesse.engine.network.NetworkClient;
import necesse.engine.network.Packet;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.network.server.ServerClient;
import necesse.inventory.container.Container;
import necesse.inventory.container.customAction.ContentCustomAction;
import necesse.level.maps.Level;
import opusliews.object.CraftingTaskBoardObjectEntity;
import opusliews.object.DynamicCraftingStationObjectEntity;
import opusliews.object.AnvilObjectEntity;
import opusliews.progression.GuideProgressionSystem;
import opusliews.crafting.CraftingTaskLogic;
import opusliews.crafting.CraftingTaskRecipe;

import java.util.Comparator;
import java.util.List;


public class CraftingTaskBoardContainer extends Container {
	public final CraftingTaskBoardObjectEntity boardEntity;
	public final ContentCustomAction addTaskAction;
	public final ContentCustomAction deleteTaskAction;
	public final ContentCustomAction moveTaskAction;
	public final ContentCustomAction updateTaskAction;
	public final ContentCustomAction setTaskPausedAction;
	public final ContentCustomAction setTaskPriorityAction;

	public CraftingTaskBoardContainer(NetworkClient client, int uniqueSeed, CraftingTaskBoardObjectEntity boardEntity) {
		super(client, uniqueSeed);
		this.boardEntity = boardEntity;

		addTaskAction = (ContentCustomAction)registerAction(new ContentCustomAction() {
			@Override
			protected void run(Packet content) {
				if (!isCurrentBoardEntity()) return;
				PacketReader reader = new PacketReader(content);
				int expectedRevision = reader.getNextInt();
				int itemID = reader.getNextInt();
				int sourceType = reader.getNextByteUnsigned();
				String recipeKey = reader.getNextString();
				if (canAddTask(itemID, sourceType, recipeKey)) {
					boolean added = boardEntity.addTask(expectedRevision, itemID, sourceType, recipeKey);
					if (!added && client.isServer()) {
						boardEntity.syncContentNow();
					} else if (added && client.isServer()
							&& (sourceType == opusliews.crafting.CraftingTask.SOURCE_FORGE
							|| boardEntity.getLinkedStationEntity() instanceof AnvilObjectEntity)) {
						GuideProgressionSystem.onAutomatedMetalworkingTaskCreated(client.getServerClient());
						if (sourceType == opusliews.crafting.CraftingTask.SOURCE_FORGE) {
							GuideProgressionSystem.onForgeAutomationTaskAdded(client.getServerClient());
						}
					}
				}
			}
		});

		deleteTaskAction = (ContentCustomAction)registerAction(new ContentCustomAction() {
			@Override
			protected void run(Packet content) {
				if (!isCurrentBoardEntity()) return;
				PacketReader reader = new PacketReader(content);
				if (!boardEntity.removeTask(reader.getNextInt(), reader.getNextInt()) && client.isServer()) boardEntity.syncContentNow();
			}
		});

		moveTaskAction = (ContentCustomAction)registerAction(new ContentCustomAction() {
			@Override
			protected void run(Packet content) {
				if (!isCurrentBoardEntity()) return;
				PacketReader reader = new PacketReader(content);
				if (!boardEntity.moveTask(reader.getNextInt(), reader.getNextInt(), reader.getNextInt()) && client.isServer()) boardEntity.syncContentNow();
			}
		});

		updateTaskAction = (ContentCustomAction)registerAction(new ContentCustomAction() {
			@Override
			protected void run(Packet content) {
				if (!isCurrentBoardEntity()) return;
				PacketReader reader = new PacketReader(content);
				if (!boardEntity.updateTask(reader.getNextInt(), reader.getNextInt(), reader.getNextByteUnsigned(), reader.getNextInt()) && client.isServer()) boardEntity.syncContentNow();
			}
		});

		setTaskPausedAction = (ContentCustomAction)registerAction(new ContentCustomAction() {
			@Override
			protected void run(Packet content) {
				if (!isCurrentBoardEntity()) return;
				PacketReader reader = new PacketReader(content);
				if (!boardEntity.setTaskPaused(reader.getNextInt(), reader.getNextInt(), reader.getNextBoolean()) && client.isServer()) boardEntity.syncContentNow();
			}
		});

		setTaskPriorityAction = (ContentCustomAction)registerAction(new ContentCustomAction() {
			@Override
			protected void run(Packet content) {
				if (!isCurrentBoardEntity()) return;
				PacketReader reader = new PacketReader(content);
				if (!boardEntity.setTaskPriority(reader.getNextInt(), reader.getNextInt(), reader.getNextBoolean()) && client.isServer()) boardEntity.syncContentNow();
			}
		});
	}

	public void addTask(int itemID, int sourceType, String recipeKey) {
		Packet packet = new Packet();
		PacketWriter writer = new PacketWriter(packet);
		writer.putNextInt(boardEntity.getTaskRevision());
		writer.putNextInt(itemID);
		writer.putNextByteUnsigned(sourceType);
		writer.putNextString(recipeKey);
		addTaskAction.runAndSend(packet);
	}

	public void deleteTask(int index) {
		Packet packet = new Packet();
		PacketWriter writer = new PacketWriter(packet);
		writer.putNextInt(boardEntity.getTaskRevision());
		writer.putNextInt(index);
		deleteTaskAction.runAndSend(packet);
	}

	public void moveTask(int from, int to) {
		Packet packet = new Packet();
		PacketWriter writer = new PacketWriter(packet);
		writer.putNextInt(boardEntity.getTaskRevision());
		writer.putNextInt(from);
		writer.putNextInt(to);
		moveTaskAction.runAndSend(packet);
	}

	public void updateTask(int index, int conditionType, int amount) {
		Packet packet = new Packet();
		PacketWriter writer = new PacketWriter(packet);
		writer.putNextInt(boardEntity.getTaskRevision());
		writer.putNextInt(index);
		writer.putNextByteUnsigned(conditionType);
		writer.putNextInt(amount);
		updateTaskAction.runAndSend(packet);
	}

	public void setTaskPaused(int index, boolean paused) {
		Packet packet = new Packet();
		PacketWriter writer = new PacketWriter(packet);
		writer.putNextInt(boardEntity.getTaskRevision());
		writer.putNextInt(index);
		writer.putNextBoolean(paused);
		setTaskPausedAction.runAndSend(packet);
	}

	public void setTaskPriority(int index, boolean priority) {
		Packet packet = new Packet();
		PacketWriter writer = new PacketWriter(packet);
		writer.putNextInt(boardEntity.getTaskRevision());
		writer.putNextInt(index);
		writer.putNextBoolean(priority);
		setTaskPriorityAction.runAndSend(packet);
	}

	public necesse.level.maps.LevelObject getLinkedStation() {
		return boardEntity.getValidLinkedStationObject();
	}

	public boolean hasValidLinkedStation() {
		return getLinkedStation() != null;
	}

	public boolean supportsForgeTasks() {
		DynamicCraftingStationObjectEntity stationEntity = boardEntity.getLinkedStationEntity();
		return stationEntity != null && stationEntity.supportsForgeLinks();
	}

	/** Recipes that can be added as tasks, sorted by item name. Recipes for the same item stay next to each other. */
	public List<CraftingTaskRecipe> getTaskRecipes(int sourceType) {
		List<CraftingTaskRecipe> result = CraftingTaskLogic.getAvailableRecipes(boardEntity, sourceType);
		result.removeIf(recipe -> recipe.getResultItem() == null);
		result.sort(Comparator.comparing((CraftingTaskRecipe recipe) -> recipe.getResultItem().getItemDisplayName(), String.CASE_INSENSITIVE_ORDER)
				.thenComparingInt(CraftingTaskRecipe::getResultItemID));
		return result;
	}

	private boolean canAddTask(int itemID, int sourceType, String recipeKey) {
		int itemRecipes = 0;
		for (CraftingTaskRecipe recipe : CraftingTaskLogic.getAvailableRecipes(boardEntity, sourceType)) {
			if (recipe.getResultItemID() != itemID) continue;
			if (recipe.getRecipeKey().equals(recipeKey)) return true;
			itemRecipes++;
		}
		return itemRecipes > 1 && CraftingTaskRecipe.ANY_RECIPE_KEY.equals(recipeKey);
	}

	private boolean isCurrentBoardEntity() {
		if (boardEntity.removed()) return false;
		Level level = client.playerMob.getLevel();
		return level != null
				&& level == boardEntity.getLevel()
				&& level.entityManager.getObjectEntity(boardEntity.tileX, boardEntity.tileY) == boardEntity;
	}

	@Override
	public boolean isValid(ServerClient client) {
		if (!super.isValid(client) || boardEntity.removed()) {
			return false;
		}

		Level level = client.getLevel();
		return level.getObject(boardEntity.tileX, boardEntity.tileY).isInInteractRange(
				level,
				boardEntity.tileX,
				boardEntity.tileY,
				client.playerMob
		);
	}
}
