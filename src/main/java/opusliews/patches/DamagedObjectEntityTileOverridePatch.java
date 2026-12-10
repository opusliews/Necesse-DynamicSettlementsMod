package opusliews.patches;

import opusliews.patching.DSMethodPatch;
import necesse.entity.DamagedObjectEntity;
import necesse.entity.TileDamageResult;
import net.bytebuddy.asm.Advice;
import opusliews.damage.DamageRepairLevelData;

@DSMethodPatch(target = DamagedObjectEntity.class, name = "doTileDamageOverride", arguments = {int.class})
public class DamagedObjectEntityTileOverridePatch {
	@Advice.OnMethodExit
	static void onExit(
			@Advice.This DamagedObjectEntity entity,
			@Advice.Return TileDamageResult result
	) {
		if (!entity.isServer() || result == null) {
			return;
		}

		DamageRepairLevelData data = DamageRepairLevelData.get(entity.getLevel(), true);
		data.recordDamage(result, -1);
	}
}
