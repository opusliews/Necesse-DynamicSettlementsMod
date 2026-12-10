package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.engine.network.PacketReader;
import necesse.inventory.container.settlement.actions.workstation.ConfigureWorkstationAction;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.SettlementLevelWorkstationActionSupport;

@DSMethodPatch(target = ConfigureWorkstationAction.class, name = "executePacket", arguments = {PacketReader.class})
public class ConfigureWorkstationMultiLevelPatch {
	@Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
	public static boolean onEnter(@Advice.This ConfigureWorkstationAction action, @Advice.Argument(0) PacketReader reader) {
		return SettlementLevelWorkstationActionSupport.handleConfigure(action, reader);
	}
}
