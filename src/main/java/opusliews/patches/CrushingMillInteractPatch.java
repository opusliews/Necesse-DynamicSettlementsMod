package opusliews.patches;

import necesse.entity.mobs.PlayerMob;
import necesse.level.gameObject.container.GrainMillBaseObject;
import necesse.level.maps.Level;
import net.bytebuddy.asm.Advice;
import opusliews.patching.DSMethodPatch;
import opusliews.reinforcement.ReinforcementContent;

/** Grain mills and crushing mills open the mill container, which adds the upgrade button. */
@DSMethodPatch(
		target = GrainMillBaseObject.class,
		name = "interact",
		arguments = {Level.class, int.class, int.class, PlayerMob.class}
)
public class CrushingMillInteractPatch {
	@Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
	public static boolean onEnter(
			@Advice.This GrainMillBaseObject object,
			@Advice.Argument(0) Level level,
			@Advice.Argument(1) int x,
			@Advice.Argument(2) int y,
			@Advice.Argument(3) PlayerMob player
	) {
		return ReinforcementContent.handleMillInteract(object, level, x, y, player);
	}
}
