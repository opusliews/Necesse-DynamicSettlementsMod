package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.inventory.container.BedContainer;
import net.bytebuddy.asm.Advice;
import opusliews.sleep.SleepSimulationSystem;

@DSMethodPatch(target = BedContainer.class, name = "tick", arguments = {})
public class DaytimeBedSleepPatch {
	@Advice.OnMethodEnter
	public static void onEnter(@Advice.This BedContainer container) {
		SleepSimulationSystem.prepareBedTick(container);
	}
}
