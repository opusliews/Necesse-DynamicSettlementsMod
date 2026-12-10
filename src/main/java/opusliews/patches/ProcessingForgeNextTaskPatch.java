package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.objectEntity.FueledProcessingInventoryObjectEntity;
import necesse.entity.objectEntity.FueledProcessingTechInventoryObjectEntity;
import net.bytebuddy.asm.Advice;
import opusliews.forge.ForgeCookingSystem;

@DSMethodPatch(target = FueledProcessingTechInventoryObjectEntity.class, name = "getNextProcessTask", arguments = {})
public class ProcessingForgeNextTaskPatch {
	@Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
	public static FueledProcessingInventoryObjectEntity.NextProcessTask onEnter(
			@Advice.This FueledProcessingTechInventoryObjectEntity objectEntity) {
		return ForgeCookingSystem.getNextProcessTask(objectEntity);
	}

	@Advice.OnMethodExit
	public static void onExit(@Advice.Enter FueledProcessingInventoryObjectEntity.NextProcessTask customTask,
			@Advice.Return(readOnly = false) FueledProcessingInventoryObjectEntity.NextProcessTask result) {
		if (customTask != null) result = customTask;
	}
}
