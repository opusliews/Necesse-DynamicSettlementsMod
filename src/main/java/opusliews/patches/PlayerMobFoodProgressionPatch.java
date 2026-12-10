package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.PlayerMob;
import necesse.inventory.item.placeableItem.consumableItem.food.FoodConsumableItem;
import net.bytebuddy.asm.Advice;
import opusliews.progression.EarlyHealthProgressionSystem;

@DSMethodPatch(target = PlayerMob.class, name = "useFoodItem", arguments = {FoodConsumableItem.class, boolean.class})
public class PlayerMobFoodProgressionPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This PlayerMob player, @Advice.Argument(0) FoodConsumableItem item, @Advice.Return boolean used) {
		if (used) EarlyHealthProgressionSystem.onFoodConsumed(player, item);
	}
}
