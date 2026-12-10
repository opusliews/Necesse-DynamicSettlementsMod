package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.engine.save.LoadData;
import necesse.level.maps.levelData.settlementData.SettlementStorageManager;
import net.bytebuddy.asm.Advice;
import opusliews.hunger.SettlementFoodAvailabilityCache;

@DSMethodPatch(target = SettlementStorageManager.class, name = "applyLoadData", arguments = {LoadData.class, int.class, int.class})
public class SettlementFoodCacheStorageLoadPatch {
    @Advice.OnMethodExit
    public static void onExit(@Advice.This SettlementStorageManager manager) {
        if (manager != null && manager.data != null) {
            SettlementFoodAvailabilityCache.invalidateTopology(manager.data, "surface-storage-load");
        }
    }
}
