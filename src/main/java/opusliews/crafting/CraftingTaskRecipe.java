package opusliews.crafting;

import necesse.engine.localization.Localization;
import necesse.engine.util.GameBlackboard;
import necesse.entity.mobs.PlayerMob;
import necesse.gfx.gameTooltips.GameTooltips;
import necesse.gfx.gameTooltips.ListGameTooltips;
import necesse.gfx.gameTooltips.SpacerGameTooltip;
import necesse.inventory.recipe.Ingredient;
import opusliews.forge.ForgeCookingInput;
import necesse.inventory.InventoryItem;
import necesse.inventory.recipe.Recipe;
import necesse.level.maps.Level;
import opusliews.forge.ForgeCookingRecipe;

public final class CraftingTaskRecipe {
	public enum Type {
		STATION,
		VANILLA_FORGE,
		CUSTOM_FORGE
	}

	/** Stored instead of a recipe key when a task may use whichever of the item's recipes has its ingredients available. */
	public static final String ANY_RECIPE_KEY = "any";

	public final Type type;
	public final Recipe recipe;
	public final ForgeCookingRecipe forgeRecipe;

	private CraftingTaskRecipe(Type type, Recipe recipe, ForgeCookingRecipe forgeRecipe) {
		this.type = type;
		this.recipe = recipe;
		this.forgeRecipe = forgeRecipe;
	}

	public static CraftingTaskRecipe station(Recipe recipe) {
		return new CraftingTaskRecipe(Type.STATION, recipe, null);
	}

	public static CraftingTaskRecipe vanillaForge(Recipe recipe) {
		return new CraftingTaskRecipe(Type.VANILLA_FORGE, recipe, null);
	}

	public static CraftingTaskRecipe customForge(ForgeCookingRecipe recipe) {
		return new CraftingTaskRecipe(Type.CUSTOM_FORGE, null, recipe);
	}

	/**
	 * Identifies this recipe among those with the same output item. Built from string IDs so it survives
	 * restarts, and without the tech so a task keeps its recipe when its station is upgraded or relinked.
	 */
	public String getRecipeKey() {
		if (type == Type.CUSTOM_FORGE) return "forge:" + forgeRecipe.stringID;
		StringBuilder key = new StringBuilder().append(recipe.resultAmount);
		for (Ingredient ingredient : recipe.ingredients) {
			key.append('|').append(ingredient.ingredientStringID).append(':').append(ingredient.getIngredientAmount());
		}
		return key.toString();
	}

	/** The same tooltip manual crafting shows: the result item followed by its ingredients. */
	public GameTooltips getTooltip(PlayerMob perspective) {
		if (type != Type.CUSTOM_FORGE) return recipe.getTooltip(perspective, new GameBlackboard());
		InventoryItem output = forgeRecipe.getOutput();
		ListGameTooltips tooltips = new ListGameTooltips();
		if (output != null) tooltips.add(output.getTooltip(perspective, new GameBlackboard()));
		tooltips.add(new SpacerGameTooltip(10));
		tooltips.add(forgeRecipe.outputAmount == 1
				? Localization.translate("misc", "recipecostsing")
				: Localization.translate("misc", "recipecostmult", "amount", (Object)forgeRecipe.outputAmount));
		addInputTooltip(tooltips, forgeRecipe.firstInput);
		addInputTooltip(tooltips, forgeRecipe.secondInput);
		return tooltips;
	}

	/** Recipes that use up a part or broken tool instead of raw materials. */
	public boolean isMeltingRecipe() {
		return type == Type.CUSTOM_FORGE && forgeRecipe.firstInput != null
				&& forgeRecipe.firstInput.resultBehavior == ForgeCookingInput.ResultBehavior.DURABILITY_USE;
	}

	private static void addInputTooltip(ListGameTooltips tooltips, ForgeCookingInput input) {
		if (input != null) tooltips.add(new Ingredient(input.itemStringID, input.amount).getTooltips());
	}

	public boolean isForgeRecipe() {
		return type != Type.STATION;
	}

	public int getResultItemID() {
		InventoryItem result = getResultItem();
		return result == null ? -1 : result.item.getID();
	}

	public InventoryItem getResultItem() {
		if (type == Type.CUSTOM_FORGE) return forgeRecipe == null ? null : forgeRecipe.getOutput();
		return recipe == null ? null : recipe.resultItem.copy(recipe.resultAmount);
	}

	public int getProcessTime(Level level) {
		return type == Type.CUSTOM_FORGE && forgeRecipe != null
				? forgeRecipe.getProcessTime(level)
				: 8000;
	}
}
