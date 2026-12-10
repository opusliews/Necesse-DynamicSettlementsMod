package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.inventory.Inventory;
import net.bytebuddy.asm.Advice;
import opusliews.hunger.SettlementFoodAvailabilityCache;

@DSMethodPatch(target = Inventory.class, name = "markDirty", arguments = {int.class})
public class SettlementFoodCacheInventoryDirtyPatch {
    @Advice.OnMethodExit
    public static void onExit(@Advice.This Inventory inventory, @Advice.Argument(0) int slot) {
        SettlementFoodAvailabilityCache.onInventorySlotChanged(inventory, slot);
    }
}
