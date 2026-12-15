package opusliews.patches;

import java.util.ArrayList;
import necesse.entity.mobs.PlayerMob;
import necesse.inventory.Inventory;
import necesse.inventory.SlotPriority;
import necesse.level.maps.Level;
import net.bytebuddy.asm.Advice;
import opusliews.patching.DSMethodPatch;
import opusliews.reinforcement.ReinforcementItemTier;

/** Recipes consume block items with the lowest added reinforcement tier first. */
@DSMethodPatch(
		target = Inventory.class,
		name = "getPriorityList",
		arguments = {Level.class, PlayerMob.class, int.class, int.class, String.class}
)
public class ReinforcedCraftingPriorityPatch {
	@Advice.OnMethodExit
	public static void onExit(
			@Advice.This Inventory inventory,
			@Advice.Argument(4) String purpose,
			@Advice.Return ArrayList<SlotPriority> result
	) {
		ReinforcementItemTier.sortLowestTierFirst(inventory, result, purpose);
	}
}
