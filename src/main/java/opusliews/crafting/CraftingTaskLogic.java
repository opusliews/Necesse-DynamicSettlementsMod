package opusliews.crafting;

import necesse.engine.localization.Localization;
import necesse.inventory.InventoryItem;
import necesse.inventory.InventoryItemsRemoved;
import necesse.inventory.InventoryRange;
import necesse.inventory.item.Item;
import necesse.inventory.recipe.Recipe;
import necesse.inventory.recipe.RecipeCraftedEvent;
import necesse.inventory.recipe.Recipes;
import necesse.inventory.recipe.Tech;
import necesse.engine.registries.RecipeTechRegistry;
import opusliews.forge.ForgeCookingRecipe;
import opusliews.forge.ForgeCookingRecipeRegistry;
import opusliews.forge.ForgeTaskSystem;
import opusliews.forge.ForgeRequirementSystem;
import necesse.level.gameObject.container.CraftingStationObject;
import necesse.level.maps.Level;
import necesse.level.maps.LevelObject;
import necesse.level.maps.levelData.settlementData.ServerSettlementData;
import necesse.level.maps.levelData.settlementData.SettlementInventory;
import opusliews.object.CraftingTaskBoardObjectEntity;
import opusliews.object.DynamicCraftingStationObjectEntity;

import java.awt.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class CraftingTaskLogic {
	private static final Object RECIPE_CACHE_LOCK = new Object();
	private static final Map<Long, List<CraftingTaskRecipe>> stationRecipeCache = new HashMap<>();
	private static Map<Integer, ForgeRecipeCandidates> forgeRecipeCandidatesByOutput;

	private CraftingTaskLogic() {
	}

	public static Recipe getRecipe(CraftingTaskBoardObjectEntity board, int itemID) {

		CraftingTaskRecipe taskRecipe = getAnvilTaskRecipe(board, itemID);
		return taskRecipe == null ? null : taskRecipe.recipe;

	}

	public static CraftingTaskRecipe getTaskRecipe(CraftingTaskBoardObjectEntity board, CraftingTask task) {

		if (task == null) return null;
		if (task.usesAnyRecipe()) return getAnyTaskRecipe(board, task);
		return task.sourceType == CraftingTask.SOURCE_FORGE
				? getForgeTaskRecipe(board, task.itemID, task.recipeKey)
				: getAnvilTaskRecipe(board, task.itemID, task.recipeKey);

	}

	/**
	 * Every recipe the task may end up using: all recipes for its item when it accepts any, with raw materials
	 * before melting down parts, otherwise just the one it resolves to.
	 */
	public static List<CraftingTaskRecipe> getTaskRecipeOptions(CraftingTaskBoardObjectEntity board, CraftingTask task) {

		ArrayList<CraftingTaskRecipe> result = new ArrayList<>();
		if (task == null) return result;
		if (!task.usesAnyRecipe()) {
			CraftingTaskRecipe recipe = getTaskRecipe(board, task);
			if (recipe != null) result.add(recipe);
			return result;
		}

		if (task.sourceType != CraftingTask.SOURCE_FORGE) {
			result.addAll(getStationTaskRecipes(board, task.itemID));
			return result;
		}
		DynamicCraftingStationObjectEntity station = getStationEntity(board);
		ForgeRecipeCandidates candidates = station == null || !station.supportsForgeLinks()
				? null
				: getForgeRecipeCandidates().get(task.itemID);
		if (candidates != null) {
			result.addAll(candidates.customRecipes);
			result.addAll(candidates.vanillaRecipes);
			result.sort(Comparator.comparing(CraftingTaskRecipe::isMeltingRecipe));
		}
		return result;

	}

	private static CraftingTaskRecipe getAnyTaskRecipe(CraftingTaskBoardObjectEntity board, CraftingTask task) {

		List<CraftingTaskRecipe> options = getTaskRecipeOptions(board, task);
		CraftingTaskRecipe firstSupplied = null;
		for (CraftingTaskRecipe option : options) {
			if (!getMissingIngredients(board, option).isEmpty()) continue;
			if (option.isForgeRecipe() || isStationReadyFor(board, option.recipe)) return option;
			if (firstSupplied == null) firstSupplied = option;
		}
		if (firstSupplied != null) return firstSupplied;
		return options.isEmpty() ? null : options.get(0);

	}

	private static boolean isStationReadyFor(CraftingTaskBoardObjectEntity board, Recipe recipe) {

		if (getStationCraftingProblem(board, recipe) != null) return false;
		DynamicCraftingStationObjectEntity station = getStationEntity(board);
		if (!ForgeRequirementSystem.requiresRunningForge(station, recipe)) return true;
		ForgeRequirementSystem.Status status = ForgeRequirementSystem.getStatus(station, recipe, getStoragePool(board));
		return status != ForgeRequirementSystem.Status.NO_LINKED_FORGE && status != ForgeRequirementSystem.Status.NO_FUEL;

	}

	public static CraftingTaskRecipe getTaskRecipe(CraftingTaskBoardObjectEntity board, int itemID) {

		CraftingTaskRecipe anvil = getAnvilTaskRecipe(board, itemID);
		return anvil != null ? anvil : getForgeTaskRecipe(board, itemID);

	}

	public static CraftingTaskRecipe getAnvilTaskRecipe(CraftingTaskBoardObjectEntity board, int itemID) {

		return getAnvilTaskRecipe(board, itemID, "");

	}

	/** With an empty recipeKey, the first registered recipe for the item. Otherwise exactly that recipe, or null. */
	public static CraftingTaskRecipe getAnvilTaskRecipe(CraftingTaskBoardObjectEntity board, int itemID, String recipeKey) {

		List<CraftingTaskRecipe> recipes = getStationTaskRecipes(board, itemID);
		if (recipeKey.isEmpty()) return recipes.isEmpty() ? null : recipes.get(0);
		return findByKey(recipes, recipeKey);

	}

	private static CraftingTaskRecipe findByKey(List<CraftingTaskRecipe> recipes, String recipeKey) {
		for (CraftingTaskRecipe recipe : recipes) {
			if (recipe.getRecipeKey().equals(recipeKey)) return recipe;
		}
		return null;
	}

	private static void addUnique(List<CraftingTaskRecipe> recipes, CraftingTaskRecipe recipe) {
		if (findByKey(recipes, recipe.getRecipeKey()) == null) recipes.add(recipe);
	}

	/** Every recipe a board can be given a task for, in registry order. */
	public static List<CraftingTaskRecipe> getAvailableRecipes(CraftingTaskBoardObjectEntity board, int sourceType) {

		ArrayList<CraftingTaskRecipe> result = new ArrayList<>();
		if (sourceType == CraftingTask.SOURCE_FORGE) {
			DynamicCraftingStationObjectEntity station = getStationEntity(board);
			if (station == null || !station.supportsForgeLinks()) return result;
			for (ForgeRecipeCandidates candidates : getForgeRecipeCandidates().values()) {
				result.addAll(candidates.customRecipes);
				result.addAll(candidates.vanillaRecipes);
			}
			return result;
		}

		HashSet<Integer> seenItems = new HashSet<>();
		Tech[] techs = getStationTechs(board);
		for (Recipe recipe : Recipes.getRecipes()) {
			int itemID = recipe.resultItem.item.getID();
			if (itemID >= 0 && recipe.matchesTechs(techs) && seenItems.add(itemID)) {
				result.addAll(getStationTaskRecipes(board, itemID));
			}
		}
		return result;

	}

	private static Tech[] getStationTechs(CraftingTaskBoardObjectEntity board) {

		LevelObject stationObject = board.getValidLinkedStationObject();
		return stationObject == null || !(stationObject.object instanceof CraftingStationObject)
				? new Tech[0]
				: ((CraftingStationObject)stationObject.object).getCraftingTechs();

	}

	private static List<CraftingTaskRecipe> getStationTaskRecipes(CraftingTaskBoardObjectEntity board, int itemID) {

		LevelObject stationObject = board.getValidLinkedStationObject();
		if (stationObject == null || !(stationObject.object instanceof CraftingStationObject)) return new ArrayList<>();

		// Crafting techs are properties of the registered station object, and the
		// recipe registry is immutable during normal world play. Cache the resolved
		// recipes by station object ID + output item ID so every status refresh does
		// not rescan the global recipe registry. The cache is process-local only: it
		// is rebuilt after restart/world load and contains no world/player state.
		long cacheKey = (((long)stationObject.object.getID()) << 32) ^ (itemID & 0xffffffffL);
		synchronized (RECIPE_CACHE_LOCK) {
			List<CraftingTaskRecipe> cached = stationRecipeCache.get(cacheKey);
			if (cached != null) return cached;
		}

		Tech[] techs = getStationTechs(board);
		ArrayList<CraftingTaskRecipe> resolved = new ArrayList<>();
		for (Recipe recipe : Recipes.getRecipes()) {
			if (recipe.resultItem.item.getID() != itemID || !recipe.matchesTechs(techs)) continue;
			addUnique(resolved, CraftingTaskRecipe.station(recipe));
		}

		synchronized (RECIPE_CACHE_LOCK) {
			stationRecipeCache.put(cacheKey, resolved);
		}
		return resolved;

	}

	public static CraftingTaskRecipe getForgeTaskRecipe(CraftingTaskBoardObjectEntity board, int itemID) {

		return getForgeTaskRecipe(board, itemID, "");

	}

	/** With an empty recipeKey, the first recipe whose ingredients are available. Otherwise exactly that recipe, or null. */
	public static CraftingTaskRecipe getForgeTaskRecipe(CraftingTaskBoardObjectEntity board, int itemID, String recipeKey) {

		DynamicCraftingStationObjectEntity station = getStationEntity(board);
		if (station == null || !station.supportsForgeLinks()) return null;

		ForgeRecipeCandidates candidates = getForgeRecipeCandidates().get(itemID);
		if (candidates == null) return null;
		if (!recipeKey.isEmpty()) {
			CraftingTaskRecipe custom = findByKey(candidates.customRecipes, recipeKey);
			return custom != null ? custom : findByKey(candidates.vanillaRecipes, recipeKey);
		}

		CraftingTaskRecipe firstForgeCandidate = candidates.customRecipes.isEmpty()
				? null
				: candidates.customRecipes.get(0);
		for (CraftingTaskRecipe candidate : candidates.customRecipes) {
			if (ForgeTaskSystem.getMissingIngredients(board, candidate).isEmpty()) return candidate;
		}

		if (!candidates.vanillaRecipes.isEmpty()) {
			CraftingTaskRecipe vanillaRecipe = candidates.vanillaRecipes.get(0);
			if (firstForgeCandidate == null
					|| ForgeTaskSystem.getMissingIngredients(board, vanillaRecipe).isEmpty()) {
				return vanillaRecipe;
			}
		}

		return firstForgeCandidate;

	}

	private static Map<Integer, ForgeRecipeCandidates> getForgeRecipeCandidates() {
		synchronized (RECIPE_CACHE_LOCK) {
			if (forgeRecipeCandidatesByOutput == null) rebuildForgeRecipeCandidateCache();
			return forgeRecipeCandidatesByOutput;
		}
	}

	private static void rebuildForgeRecipeCandidateCache() {

		HashMap<Integer, ForgeRecipeCandidates> result = new HashMap<>();
		for (ForgeCookingRecipe recipe : ForgeCookingRecipeRegistry.getRecipes()) {
			InventoryItem output = recipe.getOutput();
			if (output == null) continue;
			ForgeRecipeCandidates candidates = result.computeIfAbsent(
					output.item.getID(), ignored -> new ForgeRecipeCandidates());
			candidates.customRecipes.add(CraftingTaskRecipe.customForge(recipe));
		}

		Recipes.streamRecipes(RecipeTechRegistry.FORGE).forEach(recipe -> {
			int outputID = recipe.resultItem.item.getID();
			ForgeRecipeCandidates candidates = result.computeIfAbsent(
					outputID, ignored -> new ForgeRecipeCandidates());
			addUnique(candidates.vanillaRecipes, CraftingTaskRecipe.vanillaForge(recipe));
		});
		forgeRecipeCandidatesByOutput = result;

	}

	/**
	 * Finds which item a saved recipe makes, for saves whose numeric item ID may now belong to another item.
	 * Returns savedItemID if it still has that recipe, or if the recipe doesn't identify exactly one item.
	 */
	static int findRecipeItemID(int savedItemID, int sourceType, String recipeKey) {

		if (recipeKey.isEmpty() || CraftingTaskRecipe.ANY_RECIPE_KEY.equals(recipeKey)) return savedItemID;
		HashSet<Integer> matches = new HashSet<>();
		if (sourceType == CraftingTask.SOURCE_FORGE) {
			for (Map.Entry<Integer, ForgeRecipeCandidates> entry : getForgeRecipeCandidates().entrySet()) {
				if (findByKey(entry.getValue().customRecipes, recipeKey) != null
						|| findByKey(entry.getValue().vanillaRecipes, recipeKey) != null) matches.add(entry.getKey());
			}
		} else {
			for (Recipe recipe : Recipes.getRecipes()) {
				if (CraftingTaskRecipe.station(recipe).getRecipeKey().equals(recipeKey)) matches.add(recipe.resultItem.item.getID());
			}
		}
		return matches.size() == 1 && !matches.contains(savedItemID) ? matches.iterator().next() : savedItemID;

	}

	private static final class ForgeRecipeCandidates {
		private final ArrayList<CraftingTaskRecipe> customRecipes = new ArrayList<>();
		private final ArrayList<CraftingTaskRecipe> vanillaRecipes = new ArrayList<>();
	}

	public static DynamicCraftingStationObjectEntity getStationEntity(CraftingTaskBoardObjectEntity board) {

		return board.getLinkedStationEntity();

	}

	public static List<String> getMissingIngredients(CraftingTaskBoardObjectEntity board, CraftingTaskRecipe taskRecipe) {

		if (taskRecipe == null) return new ArrayList<>();
		return taskRecipe.isForgeRecipe()
				? ForgeTaskSystem.getMissingIngredients(board, taskRecipe)
				: getMissingIngredients(board, taskRecipe.recipe);

	}

	public static boolean canFitResult(CraftingTaskBoardObjectEntity board, CraftingTaskRecipe taskRecipe) {

		if (taskRecipe == null) return false;
		InventoryItem result = taskRecipe.getResultItem();
		if (result == null) return false;
		if (taskRecipe.isForgeRecipe()) return getStoragePool(board).canFitResult(result);
		return canFitResult(board, taskRecipe.recipe, result);

	}

	public static String getStationCraftingProblem(CraftingTaskBoardObjectEntity board, Recipe recipe) {

		DynamicCraftingStationObjectEntity station = getStationEntity(board);
		return station == null ? Localization.translate("ui", "craftingboardinvalidstation") : station.getSettlerCraftingProblem(recipe);

	}

	public static CraftingStoragePool getStoragePool(CraftingTaskBoardObjectEntity board) {

		DynamicCraftingStationObjectEntity station = getStationEntity(board);
		if (station == null) return CraftingStoragePool.from(board.getLevel(), new ArrayList<>(), new ArrayList<>());
		return CraftingStoragePool.from(board.getLevel(), station.getInputStorages(), station.getOutputStorages());

	}

	public static List<String> getMissingIngredients(CraftingTaskBoardObjectEntity board, Recipe recipe) {

		return getStoragePool(board).getMissingIngredients(recipe);

	}

	public static boolean canFitResult(CraftingTaskBoardObjectEntity board, Recipe recipe, InventoryItem result) {

		return getStoragePool(board).canFitResultAfterIngredients(recipe, result);

	}

	public static boolean hasOutputStorage(CraftingTaskBoardObjectEntity board) {

		return getStoragePool(board).hasOutputs();

	}

	public static int countSettlementStock(
			CraftingTaskBoardObjectEntity board,
			ServerSettlementData settlement,
			int itemID
	) {

		if (settlement == null) return 0;

		Level level = board.getLevel();
		Item item = necesse.engine.registries.ItemRegistry.getItem(itemID);
		if (item == null) return 0;

		int count = 0;
		DynamicCraftingStationObjectEntity station = getStationEntity(board);
		List<Point> outputPoints = station == null ? new ArrayList<>() : station.getOutputStorages();
		Set<Point> settlementStoragePoints = new HashSet<>();

		for (Object object : settlement.storageManager.getStorage()) {
			if (!(object instanceof SettlementInventory)) continue;

			SettlementInventory settlementInventory = (SettlementInventory)object;
			InventoryRange range = settlementInventory.getInventoryRange();
			if (range == null) continue;

			count += range.inventory.getAmount(
					level,
					null,
					item,
					range.startSlot,
					range.endSlot,
					"craftingstock"
			);
			settlementStoragePoints.add(new Point(settlementInventory.tileX, settlementInventory.tileY));
		}

		for (Point outputPoint : outputPoints) {
			if (settlementStoragePoints.contains(outputPoint)) continue;
			InventoryRange output = CraftingStoragePool.getLinkedStorageRange(level, outputPoint);
			if (output == null) continue;

			count += output.inventory.getAmount(
					level,
					null,
					item,
					output.startSlot,
					output.endSlot,
					"craftingstock"
			);
			settlementStoragePoints.add(new Point(outputPoint));
		}

		return count;

	}

	public static CraftResult craftOne(CraftingTaskBoardObjectEntity board, Recipe recipe) {

		CraftingStoragePool pool = getStoragePool(board);
		if (!pool.hasInputs()) return CraftResult.problem(Localization.translate("ui", "craftinginputnotlinked"));
		if (!pool.hasOutputs()) return CraftResult.problem(Localization.translate("ui", "craftingoutputnotlinked"));

		String stationProblem = getStationCraftingProblem(board, recipe);
		if (stationProblem != null) return CraftResult.problem(stationProblem);

		DynamicCraftingStationObjectEntity station = getStationEntity(board);
		if (ForgeRequirementSystem.requiresRunningForge(station, recipe)) {
			ForgeRequirementSystem.Status forgeStatus = ForgeRequirementSystem.getStatus(station, recipe, pool);
			if (forgeStatus == ForgeRequirementSystem.Status.NO_LINKED_FORGE) {
				return CraftResult.problem(Localization.translate("ui", "craftingrequireslinkedforge"));
			}
			if (forgeStatus == ForgeRequirementSystem.Status.NO_FUEL) {
				return CraftResult.problem(Localization.translate("ui", "statusmissingforgefuel"));
			}
			if (!ForgeRequirementSystem.ensureRunningForge(station, recipe, pool, 250L)) {
				return CraftResult.problem(Localization.translate("ui", "statusmissingforgefuel"));
			}
		}

		List<String> missing = pool.getMissingIngredients(recipe);
		if (!missing.isEmpty()) return CraftResult.missing(missing);

		InventoryItem expectedResult = recipe.resultItem.copy(recipe.resultAmount);
		if (!pool.canFitResultAfterIngredients(recipe, expectedResult)) {
			return CraftResult.problem(Localization.translate("ui", "craftingoutputfull"));
		}

		ArrayList<InventoryItemsRemoved> usedItems = new ArrayList<>();
		if (!pool.removeIngredients(recipe, usedItems)) {
			revertUsedItems(usedItems);
			return CraftResult.missing(pool.getMissingIngredients(recipe));
		}

		RecipeCraftedEvent event = new RecipeCraftedEvent(recipe, new ArrayList<>(usedItems));
		recipe.submitCraftedEvent(event);
		InventoryItem result = event.resultItem;
		if (!pool.canFitResult(result)) {
			revertUsedItems(usedItems);
			return CraftResult.problem(Localization.translate("ui", "craftingoutputfull"));
		}

		if (!pool.addResultOrdered(result)) {
			revertUsedItems(usedItems);
			return CraftResult.problem(Localization.translate("ui", "craftingoutputfull"));
		}

		return CraftResult.success(result);

	}

	private static void revertUsedItems(ArrayList<InventoryItemsRemoved> usedItems) {

		for (InventoryItemsRemoved used : usedItems) used.revert();

	}

	public static class CraftResult {
		public final boolean success;
		public final int producedAmount;
		public final InventoryItem resultItem;
		public final ArrayList<String> problems;

		private CraftResult(boolean success, InventoryItem resultItem, List<String> problems) {
			this.success = success;
			this.resultItem = resultItem == null ? null : resultItem.copy();
			this.producedAmount = resultItem == null ? 0 : resultItem.getAmount();
			this.problems = new ArrayList<>(problems);
		}

		public static CraftResult success(InventoryItem resultItem) {

			return new CraftResult(true, resultItem, new ArrayList<>());

		}

		public static CraftResult problem(String problem) {

			ArrayList<String> problems = new ArrayList<>();
			problems.add(problem);
			return new CraftResult(false, null, problems);

		}

		public static CraftResult missing(List<String> missing) {

			ArrayList<String> problems = new ArrayList<>();
			if (missing.isEmpty()) {
				problems.add(Localization.translate("ui", "craftingmissingingredients"));
			} else {
				problems.add(Localization.translate("ui", "craftingmissingingredientslist", "ingredients", String.join(", ", missing)));
			}
			return new CraftResult(false, null, problems);

		}
	}
}
