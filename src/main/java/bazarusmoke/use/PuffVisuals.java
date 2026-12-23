package bazarusmoke.use;

import bazarusmoke.net.ModNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

final class PuffVisuals {
	private static final int VAPOR_PER_PARTICLE = 32;

	private PuffVisuals() {}

	static void exhale(ServerLevel level, ServerPlayer player, PuffRules.Draw draw, int heldTicks, int vapor) {
		var type = draw.burnt() ? ModParticles.BURNT.get()
			: draw.smoke() ? ModParticles.SMOKE.get() : ModParticles.VAPOR.get();
		var strength = draw.at(heldTicks);
		var particle = new ModParticles.Cloud(type, strength.lifetime());
		Vec3 mouth = player.getEyePosition().add(player.getLookAngle().scale(0.55)).add(0, -0.15, 0);
		level.sendParticles(particle, mouth.x, mouth.y, mouth.z, Math.max(1, vapor / VAPOR_PER_PARTICLE), 0.12, 0.08, 0.12, 0.025);
		PassiveSmoke.add(level, mouth, particle.lifetime(), strength.strength(), strength.ticks());
	}

	static void draw(ServerPlayer player, PuffRules.Draw draw, int heldTicks) {
		PuffRules.Strength strength = draw.at(heldTicks);
		if (strength.strength() > 0) {
			ModNetwork.sendTorque(player, strength.strength(), strength.ticks(), false);
		}
	}
}
