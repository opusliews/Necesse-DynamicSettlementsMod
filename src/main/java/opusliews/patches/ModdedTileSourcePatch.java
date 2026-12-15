package opusliews.patches;

import necesse.engine.registries.TileRegistry;
import necesse.level.gameTile.GameTile;
import net.bytebuddy.asm.Advice;
import opusliews.moddedweathering.ModdedWeathering;
import opusliews.patching.DSMethodPatch;

/** Remembers which other mod registered each tile, so its weathering comes from the modded table. */
@DSMethodPatch(
		target = TileRegistry.class,
		name = "registerTile",
		arguments = {String.class, GameTile.class, float.class, boolean.class, boolean.class, boolean.class, String[].class}
)
public class ModdedTileSourcePatch {
	@Advice.OnMethodEnter
	public static void onEnter(@Advice.Argument(0) String stringID) {
		ModdedWeathering.onTileRegistered(stringID);
	}
}
