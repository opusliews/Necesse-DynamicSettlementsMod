package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.levelEvent.settlementRaidEvent.SettlementRaidLevelEvent;
import net.bytebuddy.asm.Advice;
import opusliews.raids.MultiLevelRaidSystem;

@DSMethodPatch(target = SettlementRaidLevelEvent.class, name = "over", arguments = {})
public class SettlementRaidOverMultiLevelPatch {
	@Advice.OnMethodExit
	static void onExit(@Advice.This SettlementRaidLevelEvent event) { MultiLevelRaidSystem.onRaidOver(event); }
}
