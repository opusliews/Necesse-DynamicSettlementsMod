package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.gfx.forms.components.FormStoryObjectiveComponent;
import net.bytebuddy.asm.Advice;

@DSMethodPatch(target = FormStoryObjectiveComponent.class, name = "reset", arguments = {})
public class StoryObjectiveComponentWidthPatch {
	@Advice.OnMethodEnter
	public static void onEnter(
			@Advice.This FormStoryObjectiveComponent component
	) {
		if (component.isInForm || !StoryObjectiveSidebarWidthPatch.isExpandingSidebar()) return;
		component.setWidth(StoryObjectiveSidebarWidthPatch.getExpandedObjectiveWidth());
	}
}
