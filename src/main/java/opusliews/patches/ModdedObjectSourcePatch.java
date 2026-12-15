package opusliews.patches;

import necesse.engine.registries.ObjectRegistry;
import necesse.level.gameObject.GameObject;
import net.bytebuddy.asm.Advice;
import opusliews.moddedweathering.ModdedWeathering;
import opusliews.patching.DSMethodPatch;

/** Remembers which other mod registered each object, so its weathering comes from the modded table. */
@DSMethodPatch(
		target = ObjectRegistry.class,
		name = "registerObject",
		arguments = {String.class, GameObject.class, float.class, boolean.class, boolean.class, boolean.class, String[].class}
)
public class ModdedObjectSourcePatch {
	@Advice.OnMethodEnter
	public static void onEnter(@Advice.Argument(0) String stringID) {
		ModdedWeathering.onObjectRegistered(stringID);
	}
}
