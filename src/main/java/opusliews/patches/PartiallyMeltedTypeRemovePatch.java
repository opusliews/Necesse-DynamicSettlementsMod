package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.PlayerMob;
import necesse.inventory.InventoryItem;
import necesse.inventory.item.Item;
import necesse.level.maps.Level;
import net.bytebuddy.asm.Advice;
import opusliews.forge.MeltablePartSystem;

@DSMethodPatch(
		target = Item.class,
		name = "removeInventoryAmount",
		arguments = {Level.class, PlayerMob.class, InventoryItem.class, Item.Type.class, int.class, String.class}
)
public class PartiallyMeltedTypeRemovePatch {
	@Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
	public static boolean onEnter(@Advice.Argument(2) InventoryItem item) {
		return MeltablePartSystem.isPartiallyMelted(item);
	}

	@Advice.OnMethodExit
	public static void onExit(
			@Advice.Enter boolean blocked,
			@Advice.Return(readOnly = false) int result
	) {
		if (blocked) result = 0;
	}
}
