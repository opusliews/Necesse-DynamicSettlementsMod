package opusliews.patches;

import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.engine.network.client.Client;
import necesse.engine.network.gameNetworkData.GNDItemMap;
import necesse.gfx.forms.presets.HelpForms;
import net.bytebuddy.asm.Advice;
import opusliews.logging.Logging;

@ModMethodPatch(
        target = HelpForms.class,
        name = "openHelpForm",
        arguments = {String.class, Client.class, GNDItemMap.class}
)
public class RecruitSettlerMajorObjectiveIntroPatch {
    @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
    public static boolean onEnter(@Advice.Argument(0) String key) {
        if ("majorobjectiveintro".equals(key)) {
            Logging.logMessage("[StoryObjectives] Suppressed obsolete vanilla majorobjectiveintro help form after recruitsettler");
            return true;
        }
        return false;
    }
}
