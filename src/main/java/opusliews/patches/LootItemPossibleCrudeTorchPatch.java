package opusliews.patches;

import necesse.inventory.lootTable.LootList;
import necesse.inventory.lootTable.lootItem.LootItem;
import net.bytebuddy.asm.Advice;
import opusliews.object.CrudeTorchObject;
import opusliews.patching.DSMethodPatch;
import opusliews.torch.WildTorchSystem;

/** Keeps listed possible loot in line with {@link LootItemCrudeTorchPatch}. */
@DSMethodPatch(target = LootItem.class, name = "addPossibleLoot", arguments = {LootList.class, Object[].class})
public class LootItemPossibleCrudeTorchPatch {
	@Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
	public static boolean onEnter(
			@Advice.FieldValue("itemStringID") String itemStringID,
			@Advice.FieldValue("preventLootMultiplier") boolean preventLootMultiplier,
			@Advice.Argument(0) LootList list
	) {
		if (!WildTorchSystem.isTorchLoot(itemStringID, preventLootMultiplier)) return false;
		list.add(CrudeTorchObject.stringID);
		return true;
	}
}
