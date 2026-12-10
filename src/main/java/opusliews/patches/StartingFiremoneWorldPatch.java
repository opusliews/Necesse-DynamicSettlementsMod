package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.engine.world.WorldEntity;
import net.bytebuddy.asm.Advice;
import opusliews.worldgen.StartingFiremoneFeature;

@DSMethodPatch(target = WorldEntity.class, name = "initServer", arguments = {boolean.class})
public class StartingFiremoneWorldPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This WorldEntity worldEntity) {
		StartingFiremoneFeature.generate(worldEntity);
	}
}
