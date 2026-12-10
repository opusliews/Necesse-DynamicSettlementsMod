package opusliews.patches;

import necesse.engine.gameLoop.tickManager.TickManager;
import opusliews.patching.DSMethodPatch;
import necesse.engine.state.MainGame;
import net.bytebuddy.asm.Advice;
import opusliews.earlygame.SinglePlayerPauseSystem;

@DSMethodPatch(target = MainGame.class, name = "drawHud", arguments = {TickManager.class})
public class MainGameSinglePlayerPauseDrawPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This MainGame mainGame) {
		SinglePlayerPauseSystem.drawPauseSymbol(mainGame);
	}
}
