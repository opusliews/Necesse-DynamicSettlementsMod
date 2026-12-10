package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.engine.network.PacketWriter;
import necesse.entity.mobs.friendly.human.GuardHumanMob;
import necesse.entity.mobs.friendly.human.HumanMob;
import net.bytebuddy.asm.Advice;
import opusliews.guard.GuardDutySystem;
import opusliews.guard.GuardFatigueSystem;
import opusliews.guard.GuardLevelAssignmentSystem;
import opusliews.multilevelsettlement.SettlementLevelPreferenceSystem;

@DSMethodPatch(target = HumanMob.class, name = "setupSpawnPacket", arguments = {PacketWriter.class})
public class GuardDutySetupSpawnPacketPatch {
	@Advice.OnMethodExit
	public static void onExit(@Advice.This HumanMob mob, @Advice.Argument(0) PacketWriter writer) {
		if (mob instanceof GuardHumanMob) {
			GuardHumanMob guard = (GuardHumanMob)mob;
			writer.putNextBoolean(GuardDutySystem.isNightDuty(guard));
			writer.putNextInt(GuardFatigueSystem.getFatigue(guard));
			writer.putNextByteUnsigned(GuardLevelAssignmentSystem.getAssignment(guard).ordinal());
		}
		writer.putNextByteUnsigned(SettlementLevelPreferenceSystem.getPreference(mob).ordinal());
	}
}
