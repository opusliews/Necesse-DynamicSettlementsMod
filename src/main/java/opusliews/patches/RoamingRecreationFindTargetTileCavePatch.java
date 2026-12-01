package opusliews.patches;

import java.awt.Point;

import necesse.engine.GameTileRange;
import necesse.engine.modLoader.annotations.ModMethodPatch;
import necesse.entity.mobs.Mob;
import necesse.level.maps.levelData.jobs.RoamingRecreationTileLevelJob;
import necesse.level.maps.levelData.settlementData.ZoneTester;
import net.bytebuddy.asm.Advice;
import opusliews.multilevelsettlement.SettlementJoggingSystem;

/**
 * Vanilla roaming recreation (jogging) now picks every next tile through this method, which rejects
 * non-outside tiles. In caves, use the mod's variant so jogging settlers can keep moving.
 * Vanilla streamers only start roaming jobs outside, so in caves this is only reached by the mod's jogging streamer.
 */
@ModMethodPatch(
		target = RoamingRecreationTileLevelJob.class,
		name = "findTargetTile",
		arguments = {Mob.class, int.class, int.class, GameTileRange.class, ZoneTester.class, RoamingRecreationTileLevelJob.TerrainFilter.class}
)
public class RoamingRecreationFindTargetTileCavePatch {
	@Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
	public static boolean onEnter(
			@Advice.Argument(0) Mob mob,
			@Advice.Argument(1) int centerTileX,
			@Advice.Argument(2) int centerTileY,
			@Advice.Argument(3) GameTileRange range,
			@Advice.Argument(4) ZoneTester zoneTester,
			@Advice.Argument(5) RoamingRecreationTileLevelJob.TerrainFilter terrainFilter,
			@Advice.Local("dsTarget") Point target
	) {
		if (mob == null || mob.getLevel() == null || !mob.getLevel().isCave) return false;
		target = SettlementJoggingSystem.findTargetTile(mob, centerTileX, centerTileY, range, zoneTester, terrainFilter);
		return true;
	}

	@Advice.OnMethodExit
	public static void onExit(
			@Advice.Enter boolean skipped,
			@Advice.Local("dsTarget") Point target,
			@Advice.Return(readOnly = false) Point result
	) {
		if (skipped) result = target;
	}
}
