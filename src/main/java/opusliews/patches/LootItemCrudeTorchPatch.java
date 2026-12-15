package opusliews.patches;

import necesse.engine.util.GameRandom;
import necesse.inventory.InventoryItem;
import necesse.inventory.lootTable.lootItem.LootItem;
import net.bytebuddy.asm.Advice;
import opusliews.patching.DSMethodPatch;
import opusliews.torch.WildTorchSystem;

@DSMethodPatch(target = LootItem.class, name = "getItem", arguments = {GameRandom.class})
public class LootItemCrudeTorchPatch {
	@Advice.OnMethodExit
	public static void onExit(
			@Advice.FieldValue("itemStringID") String itemStringID,
			@Advice.FieldValue("preventLootMultiplier") boolean preventLootMultiplier,
			@Advice.Return(readOnly = false) InventoryItem result
	) {
		if (WildTorchSystem.isTorchLoot(itemStringID, preventLootMultiplier)) {
			result = WildTorchSystem.toCrudeTorch(result);
		}
	}
}
