package opusliews.crafting;

import java.util.ArrayList;
import java.util.List;
import necesse.engine.network.PacketReader;
import necesse.engine.network.PacketWriter;
import necesse.engine.save.LoadData;
import necesse.engine.save.SaveData;

public class CraftingTask {
	public static final int CONDITION_CRAFT_UNITS = 0;
	public static final int CONDITION_KEEP_STOCKED = 1;

	public static final int SOURCE_ANVIL = 0;
	public static final int SOURCE_FORGE = 1;

	public static final int STATUS_FINISHED = 0;
	public static final int STATUS_IN_PROGRESS = 1;
	public static final int STATUS_PROBLEM = 2;
	public static final int STATUS_PAUSED = 3;

	public long taskID;
	public int itemID;
	/** {@link CraftingTaskRecipe#getRecipeKey()} of the chosen recipe. Empty for older tasks, which pick a recipe automatically. */
	public String recipeKey = "";
	public int sourceType;
	public int conditionType;
	public int amount;
	public boolean paused;
	public boolean priority;
	public int status = STATUS_FINISHED;
	public final ArrayList<String> problemDetails = new ArrayList<>();

	public CraftingTask(long taskID, int itemID, int sourceType, int conditionType, int amount) {
		this.taskID = taskID;
		this.itemID = itemID;
		this.sourceType = sourceType == SOURCE_FORGE ? SOURCE_FORGE : SOURCE_ANVIL;
		this.conditionType = conditionType;
		this.amount = Math.max(0, amount);
	}

	public CraftingTask(int itemID, int sourceType, int conditionType, int amount) {
		this(0L, itemID, sourceType, conditionType, amount);
	}

	public CraftingTask(int itemID, int conditionType, int amount) {
		this(0L, itemID, SOURCE_ANVIL, conditionType, amount);
	}

	public CraftingTask(LoadData data) {
		this(
				data.getLong("taskID", 0L, false),
				SavedItemID.load(data, "itemID", data.getInt("sourceType", SOURCE_ANVIL), data.getSafeString("recipeKey", "", false)),
				data.getInt("sourceType", SOURCE_ANVIL),
				data.getInt("conditionType", CONDITION_CRAFT_UNITS),
				data.getInt("amount", 0)
		);
		recipeKey = data.getSafeString("recipeKey", "", false);
		paused = data.getBoolean("paused", false, false);
		priority = data.getBoolean("priority", false, false);
	}

	public CraftingTask(PacketReader reader) {
		this(reader.getNextLong(), reader.getNextInt(), reader.getNextByteUnsigned(), reader.getNextByteUnsigned(), reader.getNextInt());
		recipeKey = reader.getNextString();
		paused = reader.getNextBoolean();
		priority = reader.getNextBoolean();
		status = reader.getNextByteUnsigned();
		int problemCount = reader.getNextByteUnsigned();
		for (int i = 0; i < problemCount; i++) {
			problemDetails.add(reader.getNextString());
		}
	}

	public void addSaveData(SaveData data) {
		data.addLong("taskID", taskID);
		SavedItemID.save(data, "itemID", itemID);
		data.addInt("sourceType", sourceType);
		data.addInt("conditionType", conditionType);
		data.addInt("amount", amount);
		if (!recipeKey.isEmpty()) data.addSafeString("recipeKey", recipeKey);
		data.addBoolean("paused", paused);
		data.addBoolean("priority", priority);
	}

	public void writePacket(PacketWriter writer) {
		writer.putNextLong(taskID);
		writer.putNextInt(itemID);
		writer.putNextByteUnsigned(sourceType);
		writer.putNextByteUnsigned(conditionType);
		writer.putNextInt(amount);
		writer.putNextString(recipeKey);
		writer.putNextBoolean(paused);
		writer.putNextBoolean(priority);
		writer.putNextByteUnsigned(status);
		writer.putNextByteUnsigned(Math.min(255, problemDetails.size()));
		for (int i = 0; i < problemDetails.size() && i < 255; i++) {
			writer.putNextString(problemDetails.get(i));
		}
	}

	public boolean usesAnyRecipe() {
		return CraftingTaskRecipe.ANY_RECIPE_KEY.equals(recipeKey);
	}

	public boolean setRuntimeStatus(int status, List<String> details) {
		boolean changed = this.status != status || !problemDetails.equals(details);
		this.status = status;
		problemDetails.clear();
		problemDetails.addAll(details);
		return changed;
	}

	public CraftingTask copy() {
		CraftingTask copy = new CraftingTask(taskID, itemID, sourceType, conditionType, amount);
		copy.recipeKey = recipeKey;
		copy.paused = paused;
		copy.priority = priority;
		copy.status = status;
		copy.problemDetails.addAll(problemDetails);
		return copy;
	}
}
