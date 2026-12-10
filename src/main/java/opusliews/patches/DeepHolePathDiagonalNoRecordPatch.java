package opusliews.patches;

import java.awt.Point;
import opusliews.patching.DSMethodPatch;
import necesse.entity.mobs.ai.path.TilePathfinding;
import net.bytebuddy.asm.Advice;
import opusliews.deephole.DeepHolePathing;

@DSMethodPatch(
		target = TilePathfinding.class,
		name = "checkCanPassDiagonalNoRecord",
		arguments = {Point.class, Point.class}
)
public class DeepHolePathDiagonalNoRecordPatch {
	@Advice.OnMethodExit
	public static void onExit(
			@Advice.This TilePathfinding finder,
			@Advice.Argument(0) Point fromTile,
			@Advice.Argument(1) Point offsetTile,
			@Advice.Return(readOnly = false) boolean result
	) {
		if (!result && DeepHolePathing.canPassDeepHoleDiagonal(finder, fromTile, offsetTile)) result = true;
	}
}
