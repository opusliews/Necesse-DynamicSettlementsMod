package opusliews.crafting;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;
import necesse.engine.GlobalData;
import necesse.engine.journal.listeners.CraftedRecipeJournalChallengeListener;
import necesse.engine.network.NetworkClient;
import necesse.engine.network.client.Client;
import necesse.engine.network.server.ServerClient;
import necesse.engine.registries.JournalChallengeRegistry;
import necesse.entity.mobs.PlayerMob;
import necesse.entity.mobs.friendly.human.HumanMob;
import necesse.inventory.Inventory;
import necesse.inventory.InventoryAddConsumer;
import necesse.inventory.InventoryItem;
import necesse.inventory.container.Container;
import necesse.inventory.container.ContainerAction;
import necesse.inventory.container.ContainerActionResult;
import necesse.inventory.container.slots.ExtractOnlyContainerSlot;
import necesse.inventory.recipe.ContainerRecipeCraftedEvent;
import necesse.inventory.recipe.Recipe;
import necesse.level.maps.Level;
import opusliews.worldgengating.WorldgenStationProgressionSystem;
import opusliews.progression.GuideProgressionSystem;
import opusliews.logging.Logging;
import opusliews.network.PacketInventoryCraftSync;
import necesse.level.maps.levelData.settlementData.settler.romancePersonalities.PlayerRomanceManager;

public final class InventoryCraftingTime {
	private static final Map<Container, CraftState> states = new WeakHashMap<>();
	private static final Map<Client, ClientProgressState> clientProgressStates = new WeakHashMap<>();

	/** Client-side safety: stop showing a full bar if the server's stop message never arrives. */
	private static final long CLIENT_STALE_GRACE_MS = 3000L;

	private static final Field serverInventoryContainerField = findServerInventoryContainerField();

	private InventoryCraftingTime() {
	}

	/**
	 * Returns the craft result, or -1 if this is not a hand craft and the game should handle it.
	 * Hand recipes are also offered by every other open container, e.g. a chest. They still use the timer and
	 * output slot of the inventory container, but can use the ingredients of the open container.
	 */
	public static int tryStartCraft(
			Container container,
			int recipeID,
			int recipeHash,
			int craftAmount,
			boolean transferToInventory
	) {
		Container inventoryContainer = getInventoryContainer(container);
		if (inventoryContainer == null) return -1;
		// Hand recipes are added first to every container, so they have the same ID in all of them.
		Recipe recipe = inventoryContainer.getRecipe(recipeID);
		boolean handRecipe = recipe != null && recipe.getRecipeHash() == recipeHash;
		if (!handRecipe) return isInventoryContainer(container) ? 0 : -1;

		container = inventoryContainer;
		CraftState state = getState(container);
		if (state.completing) return 0;

		boolean isClient = !container.client.isServer();
		// On the client the server's synced progress is the source of truth.
		if (isClient ? isClientProgressActive(container) : state.crafting) return 0;
		if (craftAmount <= 0) return 0;

		if (findIngredients(container, recipe) == null) return 0;

		// The client only predicts the result. The server starts the craft and syncs progress back.
		if (isClient) return 1;

		state.crafting = true;
		state.recipeID = recipeID;
		state.recipeHash = recipeHash;
		state.startTime = System.currentTimeMillis();
		state.durationMs = CraftingTime.get(recipe);
		sendSync(container, state);
		if (Logging.logEnabled) Logging.logMessage("[InventoryCrafting] Server craft started recipe=" + recipeID + " durationMs=" + state.durationMs);
		return 1;
	}

	public static void onInventoryContainerReplaced(Container oldContainer, Container newContainer, String side) {
		if (oldContainer == newContainer) return;
		if (oldContainer == null || newContainer == null) {
			if (Logging.logEnabled) {
				Logging.logMessage("[InventoryCrafting] Container replacement on " + side + " has null endpoint old="
						+ describeContainer(oldContainer) + " new=" + describeContainer(newContainer));
			}
			return;
		}
		if (!isInventoryContainer(oldContainer) || !isInventoryContainer(newContainer)) {
			Logging.logMessage("[InventoryCrafting] Refusing to migrate non-inventory container state on " + side
					+ " old=" + describeContainer(oldContainer) + " new=" + describeContainer(newContainer));
			return;
		}

		synchronized (states) {
			CraftState oldState = states.remove(oldContainer);
			if (oldState == null) {
				if (Logging.logEnabled) {
					Logging.logMessage("[InventoryCrafting] Inventory container replaced on " + side
							+ " with no crafting state to migrate old=" + describeContainer(oldContainer)
							+ " new=" + describeContainer(newContainer));
				}
				return;
			}

			CraftState newState = states.get(newContainer);
			if (newState == null) {
				newState = createState(newContainer);
				states.put(newContainer, newState);
			}

			InventoryItem oldOutput = oldState.outputInventory == null ? null : oldState.outputInventory.getItem(0);
			InventoryItem newOutput = newState.outputInventory == null ? null : newState.outputInventory.getItem(0);
			if (oldOutput != null) {
				if (newOutput != null) {
					Logging.logMessage("[InventoryCrafting] Output collision while migrating inventory container on " + side
							+ " old=" + describeContainer(oldContainer) + " new=" + describeContainer(newContainer));
				} else {
					newState.outputInventory.setItem(0, oldOutput);
					newState.outputInventory.markDirty(0);
					newContainer.getSlot(newState.outputSlot).markDirty();
					oldState.outputInventory.clearSlot(0);
				}
			}

			newState.crafting = oldState.crafting;
			newState.completing = oldState.completing;
			newState.recipeID = oldState.recipeID;
			newState.recipeHash = oldState.recipeHash;
			newState.startTime = oldState.startTime;
			newState.durationMs = oldState.durationMs;

			if (Logging.logEnabled) {
				Logging.logMessage("[InventoryCrafting] Migrated inventory crafting state on " + side
						+ " old=" + describeContainer(oldContainer) + " new=" + describeContainer(newContainer)
						+ " crafting=" + newState.crafting + " completing=" + newState.completing
						+ " recipeID=" + newState.recipeID + " hadOutput=" + (oldOutput != null));
			}
		}
	}

	public static String describeContainer(Container container) {
		if (container == null) return "null";
		return container.getClass().getName() + "@" + Integer.toHexString(System.identityHashCode(container))
				+ "[seed=" + container.uniqueSeed + "]";
	}

	/** Server: called every tick with the inventory container, also while another container is open. */
	public static void tick(Container container) {
		if (!isInventoryContainer(container) || !container.client.isServer()) return;

		CraftState state = getExistingState(container);
		if (state == null) return;

		if (state.crafting && !state.completing && System.currentTimeMillis() - state.startTime >= state.durationMs) {
			state.completing = true;
			try {
				completeCraft(container, state);
			}
			finally {
				state.resetCraft();
			}
			sendSync(container, state);
		}
		else if (state.outputInventory.isDirty()) {
			// The output changed some other way, e.g. the player took the item.
			sendSync(container, state);
		}
	}

	/** Server: sends the current progress and output slot contents to the owning client. */
	private static void sendSync(Container container, CraftState state) {
		state.outputInventory.clean();
		if (!container.client.isServer()) return;
		ServerClient serverClient = container.client.getServerClient();
		if (serverClient == null) return;
		long timer = state.crafting
				? ServerCraftTimer.encode(state.durationMs, System.currentTimeMillis() - state.startTime)
				: -1L;
		serverClient.sendPacket(new PacketInventoryCraftSync(timer, state.outputInventory.getItem(0)));
	}

	/** Client: applies the server's progress and output slot contents. */
	public static void applyClientSync(Client client, long timer, InventoryItem output) {
		if (client == null) return;
		synchronized (clientProgressStates) {
			ClientProgressState progressState = clientProgressStates.computeIfAbsent(client, ignored -> new ClientProgressState());
			if (timer < 0L) {
				progressState.active = false;
			} else {
				long[] decoded = ServerCraftTimer.decode(timer);
				progressState.active = true;
				progressState.durationMs = decoded[0];
				progressState.startTime = System.currentTimeMillis() - decoded[1];
			}
		}

		Container container = client.getInventoryContainer();
		if (isInventoryContainer(container)) {
			CraftState state = getState(container);
			state.outputInventory.setItem(0, output);
			state.outputInventory.markDirty(0);
			container.getSlot(state.outputSlot).markDirty();
		}
		GlobalData.updateCraftable();
	}

	/** Server: the player clicked the output slot. It belongs to the inventory container, whichever container is open. */
	public static void applyOutputAction(ServerClient client, ContainerAction action, int expectedResult) {
		Container container = getServerInventoryContainer(client);
		if (!isInventoryContainer(container)) return;

		CraftState state = getState(container);
		ContainerActionResult result = container.applyContainerAction(state.outputSlot, action);
		if (result.value != expectedResult) {
			container.markFullDirty();
			sendSync(container, state);
		}
	}

	private static boolean isClientProgressActive(Container container) {
		if (container.client.playerMob == null) return false;
		return getClientProgress(container.client.playerMob.getClient()) > 0.0F;
	}

	public static float getProgress(Container container) {
		if (!isInventoryContainer(container)) return 0.0F;

		CraftState state;
		synchronized (states) {
			state = states.get(container);
		}
		if (state == null || !state.crafting) return 0.0F;
		if (state.durationMs <= 0L) return 1.0F;
		return Math.min(1.0F, (float)(System.currentTimeMillis() - state.startTime) / (float)state.durationMs);
	}

	public static float getClientProgress(Client client) {
		if (client == null) return 0.0F;
		ClientProgressState state;
		synchronized (clientProgressStates) {
			state = clientProgressStates.get(client);
			if (state == null || !state.active) return 0.0F;
			long elapsed = System.currentTimeMillis() - state.startTime;
			if (elapsed >= state.durationMs + CLIENT_STALE_GRACE_MS) {
				// The server's "craft ended" message never arrived; stop showing the bar.
				state.active = false;
				return 0.0F;
			}
			if (state.durationMs <= 0L) return 1.0F;
			return Math.max(0.001F, Math.min(1.0F, (float)elapsed / (float)state.durationMs));
		}
	}

	public static int getOutputSlot(Container container) {
		if (!isInventoryContainer(container)) return -1;
		return getState(container).outputSlot;
	}

	public static void onInventoryClosed(PlayerMob player) {
		if (player == null) return;

		NetworkClient networkClient = player.getNetworkClient();
		if (networkClient == null) return;

		Container container;
		if (networkClient.isServer()) {
			// Not getContainer(): that is the open chest when the inventory closes together with it.
			container = getServerInventoryContainer(networkClient.getServerClient());
		} else if (networkClient.isClient() && player.getClient() != null) {
			container = player.getClient().getInventoryContainer();
		} else {
			return;
		}

		if (!isInventoryContainer(container)) return;
		CraftState state = getExistingState(container);
		if (state == null) return;

		state.resetCraft();
		collectOutput(container, state);
		if (networkClient.isServer()) sendSync(container, state);

		if (networkClient.isClient() && player.getClient() != null) {
			synchronized (clientProgressStates) {
				ClientProgressState progressState = clientProgressStates.get(player.getClient());
				if (progressState != null) progressState.active = false;
			}
		}
	}

	private static void completeCraft(Container container, CraftState state) {
		Recipe recipe = container.getRecipe(state.recipeID);
		if (recipe == null || recipe.getRecipeHash() != state.recipeHash) return;
		Collection<Inventory> ingredients = findIngredients(container, recipe);
		if (ingredients == null) return;

		ContainerRecipeCraftedEvent event = new ContainerRecipeCraftedEvent(
				recipe,
				recipe.craft(container.client.playerMob.getLevel(), container.client.playerMob, ingredients),
				container
		);
		recipe.submitCraftedEvent(event);

		InventoryItem resultItem = event.resultItem;
		if (resultItem == null) {
			event.itemsUsed.forEach(removed -> removed.revert());
			return;
		}

		collectOutput(container, state);
		resultItem.setNew(true);
		state.outputInventory.setItem(0, resultItem);
		container.getSlot(state.outputSlot).markDirty();

		if (container.client.isServer()) {
			WorldgenStationProgressionSystem.recordCraftedRecipe(container.client.playerMob, recipe);
			GuideProgressionSystem.recordCraftedRecipe(container.client.playerMob, recipe);
			ServerClient serverClient = container.client.getServerClient();
			serverClient.newStats.crafted_items.increment(1);
			JournalChallengeRegistry.handleListeners(
					serverClient,
					CraftedRecipeJournalChallengeListener.class,
					challenge -> challenge.onCraftedRecipe(serverClient, recipe, 1)
			);

			if (!serverClient.adventureParty.isEmpty()) {
				Iterator iterator = serverClient.adventureParty.getMobs().iterator();
				while (iterator.hasNext()) {
					HumanMob settler = (HumanMob)iterator.next();
					PlayerRomanceManager romanceManager = settler.getRomanceManager(serverClient, false);
					if (romanceManager != null) romanceManager.onCraftedRecipe(serverClient, recipe, 1);
				}
			}
		}
	}

	private static void collectOutput(Container container, CraftState state) {
		InventoryItem item = state.outputInventory.getItem(0);
		if (item == null) return;

		if (!container.client.isServer()) {
			// The server adds the item to the player's inventory, which Necesse syncs to the client.
			state.outputInventory.clearSlot(0);
			container.getSlot(state.outputSlot).markDirty();
			return;
		}

		PlayerMob player = container.client.playerMob;
		player.getInv().addItem(item, true, "addback", (InventoryAddConsumer)null);
		if (item.getAmount() > 0 && container.client.isServer()) {
			Level level = player.getLevel();
			if (level != null) {
				level.entityManager.pickups.add(item.getPickupEntity(level, player.getX(), player.getY()));
			}
		}

		state.outputInventory.clearSlot(0);
		state.outputInventory.markDirty(0);
		container.getSlot(state.outputSlot).markDirty();
	}

	private static boolean isInventoryContainer(Container container) {
		return container != null && container.getClass() == Container.class && container.uniqueSeed == 0;
	}

	/** The player's own inventory container, also if the given one is an open chest or a replaced inventory container. */
	private static Container getInventoryContainer(Container container) {
		if (container == null || container.client == null) return null;

		Container current = null;
		if (container.client.isServer()) {
			current = getServerInventoryContainer(container.client.getServerClient());
		}
		else {
			Client client = getClient(container);
			if (client != null) current = client.getInventoryContainer();
		}
		if (isInventoryContainer(current)) return current;
		return isInventoryContainer(container) ? container : null;
	}

	private static Container getActiveContainer(Container container) {
		if (container.client.isServer()) return container.client.getServerClient().getContainer();
		Client client = getClient(container);
		return client == null ? null : client.getContainer();
	}

	private static Client getClient(Container container) {
		return container.client.playerMob == null ? null : container.client.playerMob.getClient();
	}

	/** The player's inventories if they have all ingredients, otherwise those of the open container, or null if neither do. */
	private static Collection<Inventory> findIngredients(Container inventoryContainer, Recipe recipe) {
		Collection<Inventory> own = inventoryContainer.getCraftInventories();
		if (inventoryContainer.canCraftRecipe(recipe, own, false).canCraft()) return own;

		Container active = getActiveContainer(inventoryContainer);
		if (active == null || active == inventoryContainer) return null;
		Collection<Inventory> open = active.getCraftInventories();
		return active.canCraftRecipe(recipe, open, false).canCraft() ? open : null;
	}

	private static Container getServerInventoryContainer(ServerClient client) {
		if (client == null || serverInventoryContainerField == null) return null;
		try {
			return (Container)serverInventoryContainerField.get(client);
		} catch (IllegalAccessException e) {
			return null;
		}
	}

	private static Field findServerInventoryContainerField() {
		try {
			Field field = ServerClient.class.getDeclaredField("inventoryContainer");
			field.setAccessible(true);
			return field;
		} catch (ReflectiveOperationException | RuntimeException e) {
			Logging.logMessage("[InventoryCrafting] Could not access the server inventory container: " + e);
			return null;
		}
	}

	private static CraftState getExistingState(Container container) {
		synchronized (states) {
			return states.get(container);
		}
	}

	private static CraftState getState(Container container) {
		synchronized (states) {
			CraftState state = states.get(container);
			if (state != null) return state;

			state = createState(container);
			states.put(container, state);
			return state;
		}
	}

	private static CraftState createState(Container container) {
		CraftState state = new CraftState();
		state.outputInventory = new Inventory(1);
		state.outputInventory.filter = (slot, item) -> item == null;
		state.outputSlot = container.addSlot(new ExtractOnlyContainerSlot(state.outputInventory, 0));
		container.getCraftInventories().remove(state.outputInventory);
		final int outputSlot = state.outputSlot;
		container.addQuickTransferOption(slot -> slot != null && slot.getContainerIndex() == outputSlot, outputSlot, outputSlot, container.CLIENT_HOTBAR_START, container.CLIENT_HOTBAR_END);
		container.addQuickTransferOption(slot -> slot != null && slot.getContainerIndex() == outputSlot, outputSlot, outputSlot, container.CLIENT_INVENTORY_START, container.CLIENT_INVENTORY_END);
		if (Logging.logEnabled) {
			Logging.logMessage("[InventoryCrafting] Created crafting state/output slot for " + describeContainer(container)
					+ " outputSlot=" + outputSlot);
		}
		return state;
	}

	private static final class ClientProgressState {
		private boolean active;
		private long startTime;
		private long durationMs = CraftingTime.DEFAULT_TIME_MS;
	}

	private static final class CraftState {
		private boolean crafting;
		private boolean completing;
		private int recipeID = -1;
		private int recipeHash;
		private long startTime;
		private long durationMs = CraftingTime.DEFAULT_TIME_MS;
		private Inventory outputInventory;
		private int outputSlot = -1;

		private void resetCraft() {
			crafting = false;
			completing = false;
			recipeID = -1;
			recipeHash = 0;
			startTime = 0L;
			durationMs = CraftingTime.DEFAULT_TIME_MS;
		}
	}
}
