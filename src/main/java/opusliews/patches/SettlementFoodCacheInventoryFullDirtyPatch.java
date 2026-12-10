package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.inventory.Inventory;
import net.bytebuddy.asm.Advice;
import opusliews.hunger.SettlementFoodAvailabilityCache;

@DSMethodPatch(target = Inventory.class, name = "markFullDirty", arguments = {})
public class SettlementFoodCacheInventoryFullDirtyPatch {
    @Advice.OnMethodExit
    public static void onExit(@Advice.This Inventory inventory) {
        SettlementFoodAvailabilityCache.onInventoryFullyChanged(inventory);
    }
}
