package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.engine.network.packet.PacketPlayerItemMobInteract;
import necesse.entity.mobs.Mob;
import necesse.entity.mobs.PlayerMob;
import net.bytebuddy.asm.Advice;
import opusliews.trapdoor.TrapdoorSystem;
import opusliews.deephole.DeepHoleSystem;

@DSMethodPatch(target = PlayerMob.class, name = "runServerItemMobInteract", arguments = {PacketPlayerItemMobInteract.class, Mob.class})
public class TrapdoorPlayerServerMobInteractPatch {
	@Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
	public static boolean onEnter(@Advice.This PlayerMob player) {
		return TrapdoorSystem.isHidden(player) || DeepHoleSystem.isTransitioning(player);
	}
}
