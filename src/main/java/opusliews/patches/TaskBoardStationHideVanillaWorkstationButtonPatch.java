package opusliews.patches;

import necesse.gfx.forms.Form;
import necesse.gfx.forms.presets.containerComponent.settlement.SettlementObjectStatusFormManager;
import necesse.inventory.container.settlement.SettlementDependantContainer;
import net.bytebuddy.asm.Advice;
import opusliews.container.DynamicCraftingStationContainer;
import opusliews.patching.DSMethodPatch;

/**
 * Stations that link to a Crafting Task Board are automated through that board, so they do not get the
 * vanilla settlement workstation button. Stations without board support keep it: it is their automation.
 */
@DSMethodPatch(target = SettlementObjectStatusFormManager.class,
		name = "addWorkstationConfigButton", arguments = {Form.class, int.class, int.class})
public class TaskBoardStationHideVanillaWorkstationButtonPatch {
	@Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
	public static boolean onEnter(@Advice.FieldValue("container") SettlementDependantContainer container) {
		return container instanceof DynamicCraftingStationContainer;
	}
}
