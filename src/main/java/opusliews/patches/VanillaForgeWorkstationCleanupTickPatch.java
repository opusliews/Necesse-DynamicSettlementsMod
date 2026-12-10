package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.level.maps.levelData.settlementData.ServerSettlementData;
import net.bytebuddy.asm.Advice;
import opusliews.forge.VanillaForgeWorkstationCleanup;

@DSMethodPatch(target = ServerSettlementData.class, name = "serverTick", arguments = {})
public class VanillaForgeWorkstationCleanupTickPatch {
    @Advice.OnMethodEnter
    public static void onEnter(@Advice.This ServerSettlementData settlement) {
        VanillaForgeWorkstationCleanup.tick(settlement);
    }
}
